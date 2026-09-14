/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.neo4j;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.jspecify.annotations.Nullable;
import org.neo4j.cypherdsl.support.schema_name.SchemaNames;
import org.neo4j.driver.Driver;
import org.neo4j.driver.SessionConfig;
import org.neo4j.driver.TransactionContext;
import org.neo4j.driver.Value;
import org.neo4j.driver.Values;
import org.neo4j.driver.summary.ResultSummary;

import org.springframework.ai.document.Document;
import org.springframework.ai.document.DocumentMetadata;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingOptions;
import org.springframework.ai.observation.conventions.VectorStoreProvider;
import org.springframework.ai.observation.conventions.VectorStoreSimilarityMetric;
import org.springframework.ai.vectorstore.AbstractVectorStoreBuilder;
import org.springframework.ai.vectorstore.EmbeddedDocument;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.filter.FilterExpressionConverter;
import org.springframework.ai.vectorstore.neo4j.filter.Neo4jVectorFilterExpressionConverter;
import org.springframework.ai.vectorstore.observation.AbstractObservationVectorStore;
import org.springframework.ai.vectorstore.observation.VectorStoreObservationContext;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

/**
 * Neo4j-based vector store implementation using Neo4j's vector search capabilities.
 *
 * <p>
 * The store uses Neo4j's vector search functionality to persist and query vector
 * embeddings along with their associated document content and metadata. The
 * implementation leverages Neo4j's HNSW (Hierarchical Navigable Small World) algorithm
 * for efficient k-NN search operations.
 * </p>
 *
 * <p>
 * Features:
 * </p>
 * <ul>
 * <li>Automatic schema initialization with configurable index creation</li>
 * <li>Support for multiple distance functions: Cosine and Euclidean</li>
 * <li>Metadata filtering using Neo4j's WHERE clause expressions</li>
 * <li>Configurable similarity thresholds for search results</li>
 * <li>Batch processing support with configurable strategies</li>
 * <li>Observation and metrics support through Micrometer</li>
 * </ul>
 *
 * <p>
 * Basic usage example:
 * </p>
 * <pre>{@code
 * Neo4jVectorStore vectorStore = Neo4jVectorStore.builder(driver, embeddingModel)
 *     .initializeSchema(true)
 *     .build();
 *
 * // Add documents
 * vectorStore.add(List.of(
 *     new Document("content1", Map.of("key1", "value1")),
 *     new Document("content2", Map.of("key2", "value2"))
 * ));
 *
 * // Search with filters
 * List<Document> results = vectorStore.similaritySearch(
 *     SearchRequest.query("search text")
 *         .withTopK(5)
 *         .withSimilarityThreshold(0.7)
 *         .withFilterExpression("key1 == 'value1'")
 * );
 * }</pre>
 *
 * <p>
 * Advanced configuration example:
 * </p>
 * <pre>{@code
 * Neo4jVectorStore vectorStore = Neo4jVectorStore.builder(driver, embeddingModel)
 *     .databaseName("neo4j")
 *     .distanceType(Neo4jDistanceType.COSINE)
 *     .dimensions(1536)
 *     .label("CustomDocument")
 *     .embeddingProperty("vector")
 *     .indexName("custom-vectors")
 *     .initializeSchema(true)
 *     .batchingStrategy(new TokenCountBatchingStrategy())
 *     .build();
 * }</pre>
 *
 * <p>
 * Requirements:
 * </p>
 * <ul>
 * <li>Neo4j 5.15 or later</li>
 * <li>Node schema with id (string), text (string), metadata (object), and embedding
 * (vector) properties</li>
 * </ul>
 *
 * <p>
 * Distance Functions:
 * </p>
 * <ul>
 * <li>cosine: Default, suitable for most use cases. Measures cosine similarity between
 * vectors.</li>
 * <li>euclidean: Euclidean distance between vectors. Lower values indicate higher
 * similarity.</li>
 * </ul>
 *
 * @author Gerrit Meier
 * @author Michael Simons
 * @author Christian Tzolov
 * @author Thomas Vitale
 * @author Soby Chacko
 * @author Jihoon Kim
 * @author chabinhwang
 * @since 1.0.0
 */
public class Neo4jVectorStore extends AbstractObservationVectorStore implements InitializingBean {

	private static final Log logger = LogFactory.getLog(Neo4jVectorStore.class);

	public static final int DEFAULT_TRANSACTION_SIZE = 10_000;

	public static final String DEFAULT_LABEL = "Document";

	public static final String DEFAULT_INDEX_NAME = "spring-ai-document-index";

	public static final String DEFAULT_EMBEDDING_PROPERTY = "embedding";

	public static final String DEFAULT_ID_PROPERTY = "id";

	public static final String DEFAULT_TEXT_PROPERTY = "text";

	public static final String DEFAULT_CONSTRAINT_NAME = DEFAULT_LABEL + "_unique_idx";

	private static final Map<Neo4jDistanceType, VectorStoreSimilarityMetric> SIMILARITY_TYPE_MAPPING = Map.of(
			Neo4jDistanceType.COSINE, VectorStoreSimilarityMetric.COSINE, Neo4jDistanceType.EUCLIDEAN,
			VectorStoreSimilarityMetric.EUCLIDEAN);

	private static final int UNKNOWN_DIMENSIONS = -1;

	// An index without vector.dimensions indexes vectors of any size
	private static final int ANY_DIMENSIONS = 0;

	private static final String METADATA_PREFIX = "metadata.";

	private final Driver driver;

	private final SessionConfig sessionConfig;

	private final int embeddingDimension;

	private final Neo4jDistanceType distanceType;

	private final String embeddingProperty;

	private final String label;

	private final String indexName;

	private final String indexNameNotSanitized;

	private final String idProperty;

	private final String textProperty;

	private final String constraintName;

	private final boolean initializeSchema;

	private final FilterExpressionConverter filterExpressionConverter;

	private final SearchStrategy searchStrategy;

	private final List<String> filterableMetadataFields;

	// Cache for vectorDimensions(); a failed or missing read is not stored.
	private volatile int resolvedVectorDimensions = UNKNOWN_DIMENSIONS;

	protected Neo4jVectorStore(Builder builder) {
		super(builder);

		Assert.notNull(builder.driver, "Neo4j driver must not be null");

		this.driver = builder.driver;
		this.sessionConfig = builder.sessionConfig;
		this.embeddingDimension = builder.embeddingDimension.orElse(UNKNOWN_DIMENSIONS);
		this.distanceType = builder.distanceType;
		this.embeddingProperty = SchemaNames.sanitize(builder.embeddingProperty).orElseThrow();
		this.label = SchemaNames.sanitize(builder.label).orElseThrow();
		this.indexNameNotSanitized = builder.indexName;
		this.indexName = SchemaNames.sanitize(builder.indexName, true).orElseThrow();
		this.idProperty = SchemaNames.sanitize(builder.idProperty).orElseThrow();
		this.textProperty = SchemaNames.sanitize(builder.textProperty).orElseThrow();
		this.constraintName = SchemaNames.sanitize(builder.constraintName).orElseThrow();
		this.initializeSchema = builder.initializeSchema;
		this.filterExpressionConverter = builder.filterExpressionConverter;
		this.searchStrategy = builder.searchStrategy;
		this.filterableMetadataFields = List.copyOf(builder.filterableMetadataFields);
		Assert.isTrue(this.searchStrategy == SearchStrategy.SEARCH || this.filterableMetadataFields.isEmpty(),
				"filterableMetadataFields requires the SEARCH strategy");
		Assert.isTrue(
				this.searchStrategy != SearchStrategy.SEARCH
						|| this.filterExpressionConverter.getClass() == Neo4jVectorFilterExpressionConverter.class,
				"The SEARCH strategy does not support a custom filterExpressionConverter");
	}

	@Override
	public void doAdd(List<Document> documents) {

		List<float[]> embeddings = this.embeddingModel.embed(documents, EmbeddingOptions.builder().build(),
				this.batchingStrategy);

		var rows = IntStream.range(0, documents.size())
			.mapToObj(i -> documentToRecord(documents.get(i), embeddings.get(i), List.of()))
			.toList();

		try (var session = this.driver.session(this.sessionConfig)) {
			session.executeWrite(tx -> writeRows(tx, rows));
		}
	}

	private ResultSummary writeRows(TransactionContext tx, List<Map<String, Object>> rows) {
		var statement = """
					UNWIND $rows AS row
					MERGE (u:%s {%2$s: row.id})
						SET u += row.properties
					WITH row, u
					CALL db.create.setNodeVectorProperty(u, $embeddingProperty, row[$embeddingProperty])
				""".formatted(this.label, this.idProperty);
		return tx.run(statement, Map.of("rows", rows, "embeddingProperty", this.embeddingProperty)).consume();
	}

	@Override
	protected boolean supportsUpsert() {
		return true;
	}

	@Override
	protected void doUpsert(List<EmbeddedDocument> entries) {
		// Neo4j stores a vector of the wrong size without complaint and the index then
		// skips the node, so it can never be found. So the whole batch is checked first,
		// and nothing is written when the size is unknown.
		int expected = vectorDimensions();
		if (expected == UNKNOWN_DIMENSIONS) {
			throw new IllegalStateException("Could not determine the vector size of index " + this.indexNameNotSanitized
					+ ". Make sure the index exists and can be read.");
		}
		for (int i = 0; i < entries.size(); i++) {
			checkDimensions("Embedding at index " + i, entries.get(i).embedding().length, expected);
		}

		// Writing the same id twice in a batch leaves the later entry, so only that one
		// is written
		Map<String, EmbeddedDocument> latest = new LinkedHashMap<>();
		entries.forEach(entry -> latest.put(entry.document().getId(), entry));
		List<String> ids = latest.keySet().stream().sorted().toList();
		try (var session = this.driver.session(this.sessionConfig)) {
			// One transaction, so the batch is written completely or not at all
			session.executeWrite(tx -> {
				lockNodes(tx, ids);
				Map<String, List<String>> storedKeys = storedMetadataKeys(tx, ids);
				var rows = latest.values()
					.stream()
					.map(entry -> documentToRecord(entry.document(), entry.embedding(),
							storedKeys.getOrDefault(entry.document().getId(), List.of())))
					.toList();
				return writeRows(tx, rows);
			});
		}
	}

	/**
	 * Creates the missing nodes and write-locks all of them, so a concurrent upsert of
	 * the same id waits until this one commits and then sees its metadata keys. The ids
	 * are sorted so that two batches lock in the same order.
	 */
	private void lockNodes(TransactionContext tx, List<String> ids) {
		var statement = """
				UNWIND $ids AS id
				MERGE (u:%s {%2$s: id})
				SET u.%2$s = id
				""".formatted(this.label, this.idProperty);
		tx.run(statement, Map.of("ids", ids)).consume();
	}

	/**
	 * The metadata properties each node has now, so that a replacement can remove the
	 * keys the new document no longer has.
	 */
	private Map<String, List<String>> storedMetadataKeys(TransactionContext tx, List<String> ids) {
		var statement = """
				MATCH (u:%s) WHERE u.%2$s IN $ids
				RETURN u.%2$s AS id, [k IN keys(u) WHERE k STARTS WITH $prefix] AS keys
				""".formatted(this.label, this.idProperty);
		Map<String, List<String>> storedKeys = new HashMap<>();
		tx.run(statement, Map.of("ids", ids, "prefix", METADATA_PREFIX))
			.forEachRemaining(r -> storedKeys.put(r.get("id").asString(), r.get("keys").asList(Value::asString)));
		return storedKeys;
	}

	@Override
	public void doDelete(List<String> idList) {

		try (var session = this.driver.session(this.sessionConfig)) {

			// Those queries with internal, cypher based transaction management cannot be
			// run with executeWrite
			session
				.run("""
						MATCH (n:%s) WHERE n.%s IN $ids
						CALL { WITH n DETACH DELETE n } IN TRANSACTIONS OF $transactionSize ROWS
						""".formatted(this.label, this.idProperty),
						Map.of("ids", idList, "transactionSize", DEFAULT_TRANSACTION_SIZE))
				.consume();
		}
	}

	@Override
	protected void doDelete(Filter.Expression filterExpression) {
		Assert.notNull(filterExpression, "Filter expression must not be null");

		try (var session = this.driver.session(this.sessionConfig)) {
			String whereClause = this.filterExpressionConverter.convertExpression(filterExpression);

			// Create Cypher query with transaction batching
			String cypher = """
					MATCH (node:%s) WHERE %s
					CALL { WITH node DETACH DELETE node } IN TRANSACTIONS OF $transactionSize ROWS
					""".formatted(this.label, whereClause);

			var summary = session.run(cypher, Map.of("transactionSize", DEFAULT_TRANSACTION_SIZE)).consume();

			if (logger.isDebugEnabled()) {
				logger.debug("Deleted " + summary.counters().nodesDeleted() + " nodes matching filter expression");
			}
		}
		catch (Exception e) {
			if (logger.isErrorEnabled()) {
				logger.error("Failed to delete nodes by filter: " + e.getMessage(), e);
			}
			throw new IllegalStateException("Failed to delete nodes by filter", e);
		}
	}

	@Override
	public List<Document> doSimilaritySearch(SearchRequest request) {
		Assert.isTrue(request.getTopK() > 0, "The number of documents to returned must be greater than zero");
		Assert.isTrue(request.getSimilarityThreshold() >= 0 && request.getSimilarityThreshold() <= 1,
				"The similarity score is bounded between 0 and 1; least to most similar respectively.");

		// Convert the filter first, so an invalid one fails before the model is called
		SearchStatement statement = searchStatement(request);
		float[] embedding = this.embeddingModel.embed(request.getQuery());
		return searchByEmbedding(embedding, statement);
	}

	@Override
	protected boolean supportsQueryEmbeddingSearch() {
		return true;
	}

	@Override
	protected List<Document> doSimilaritySearch(float[] queryEmbedding, SearchRequest request) {
		// Neo4j rejects a query vector of the wrong size; checking here gives the same
		// error before the query whenever the size is known.
		checkDimensions("Query embedding", queryEmbedding.length, vectorDimensions());
		return searchByEmbedding(queryEmbedding, searchStatement(request));
	}

	private SearchStatement searchStatement(SearchRequest request) {
		return (this.searchStrategy == SearchStrategy.SEARCH) ? searchClauseStatement(request)
				: vectorQueryStatement(request);
	}

	private SearchStatement vectorQueryStatement(SearchRequest request) {
		StringBuilder condition = new StringBuilder("score >= $threshold");
		if (request.hasFilterExpression()) {
			Assert.state(request.getFilterExpression() != null, "filter expression can't be null");
			condition.append(" AND ")
				.append(this.filterExpressionConverter.convertExpression(request.getFilterExpression()));
		}
		String query = """
				CALL db.index.vector.queryNodes($indexName, $numberOfNearestNeighbours, $embeddingValue)
				YIELD node, score
				WHERE %s
				RETURN node, score""".formatted(condition);
		return new SearchStatement(query, Map.of("indexName", this.indexNameNotSanitized, "numberOfNearestNeighbours",
				request.getTopK(), "threshold", request.getSimilarityThreshold()));
	}

	private SearchStatement searchClauseStatement(SearchRequest request) {
		var parameters = new HashMap<String, Object>();
		String filterClause = "";
		var filter = request.getFilterExpression();
		if (filter != null) {
			var converted = Neo4jSearchFilter.convert(filter, this.filterableMetadataFields);
			filterClause = "WHERE " + converted.predicate();
			parameters.putAll(converted.parameters());
		}
		parameters.put("topK", request.getTopK());
		parameters.put("threshold", request.getSimilarityThreshold());
		String query = """
				CYPHER 25
				MATCH (node:%s)
				SEARCH node IN (
					VECTOR INDEX %s
					FOR $embeddingValue
					%s
					LIMIT $topK
				) SCORE AS score
				WHERE score >= $threshold
				RETURN node, score
				""".formatted(this.label, this.indexName, filterClause);
		return new SearchStatement(query, parameters);
	}

	private List<Document> searchByEmbedding(float[] queryEmbedding, SearchStatement statement) {
		var parameters = new HashMap<>(statement.parameters());
		parameters.put("embeddingValue", Values.value(queryEmbedding));
		try (var session = this.driver.session(this.sessionConfig)) {
			return session.executeRead(tx -> tx.run(statement.query(), parameters).list(this::recordToDocument));
		}
	}

	@Override
	public void afterPropertiesSet() {

		if (!this.initializeSchema) {
			return;
		}

		try (var session = this.driver.session(this.sessionConfig)) {
			session.executeWriteWithoutResult(tx -> tx
				.run("CREATE CONSTRAINT %s IF NOT EXISTS FOR (n:%s) REQUIRE n.%s IS UNIQUE"
					.formatted(this.constraintName, this.label, this.idProperty))
				.consume());
		}

		// Ask the model for the size only when the index is known to be missing. Any
		// other lookup failure fails startup, since the index may well exist.
		Value existing;
		try {
			existing = readIndexDimensions();
		}
		catch (RuntimeException ex) {
			throw new IllegalStateException(
					"Could not check whether vector index " + this.indexNameNotSanitized + " exists", ex);
		}

		try (var session = this.driver.session(this.sessionConfig)) {
			if (existing == null) {
				int dimensions = (this.embeddingDimension > 0) ? this.embeddingDimension
						: this.embeddingModel.dimensions();
				String filterProperties = this.filterableMetadataFields.stream()
					.map(field -> "n." + SchemaNames.sanitize(METADATA_PREFIX + field, true).orElseThrow())
					.collect(Collectors.joining(", "));
				String filterDefinition = filterProperties.isEmpty() ? "" : "WITH [" + filterProperties + "]";
				var statement = """
						%sCREATE VECTOR INDEX %s IF NOT EXISTS FOR (n:%s) ON (n.%s)
						%s
								OPTIONS {indexConfig: {
								`vector.dimensions`: %d,
								`vector.similarity_function`: '%s'
								}}
						""".formatted(this.searchStrategy == SearchStrategy.SEARCH ? "CYPHER 25 " : "", this.indexName,
						this.label, this.embeddingProperty, filterDefinition, dimensions, this.distanceType.name);
				session.executeWriteWithoutResult(tx -> tx.run(statement).consume());
			}

			// Bad idea to retry this...
			session.run("CALL db.awaitIndexes()").consume();
		}

		if (existing == null) {
			// Another process may have created the index first with a different size,
			// and IF NOT EXISTS keeps that one, so the size is read back.
			try {
				existing = readIndexDimensions();
			}
			catch (RuntimeException ex) {
				throw new IllegalStateException(
						"Could not read vector index " + this.indexNameNotSanitized + " after creating it", ex);
			}
			if (existing == null) {
				throw new IllegalStateException("Vector index " + this.indexNameNotSanitized
						+ " does not exist after creating it. Neo4j skips the creation when an index on the same"
						+ " label and property already exists under another name.");
			}
		}
		if (this.searchStrategy == SearchStrategy.SEARCH) {
			checkSearchIndex();
		}
		cacheDimensions(existing);
	}

	/**
	 * Checks that the vector index has what the SEARCH strategy needs, since IF NOT
	 * EXISTS keeps an existing index as it is.
	 */
	private void checkSearchIndex() {
		try (var session = this.driver.session(this.sessionConfig)) {
			var index = session.run("""
					SHOW VECTOR INDEXES YIELD name, entityType, labelsOrTypes, properties, options
					WHERE name = $indexName
					RETURN entityType, labelsOrTypes, properties, options
					""", Map.of("indexName", this.indexNameNotSanitized)).single();
			var properties = index.get("properties").asList(Value::asString);
			var labels = index.get("labelsOrTypes").asList(Value::asString);
			var config = index.get("options").get("indexConfig");
			Value dimensions = config.get("vector.dimensions");
			boolean compatible = "NODE".equals(index.get("entityType").asString()) && labels.size() == 1
					&& SchemaNames.sanitize(labels.get(0)).orElseThrow().equals(this.label) && !properties.isEmpty()
					&& SchemaNames.sanitize(properties.get(0)).orElseThrow().equals(this.embeddingProperty)
					&& this.filterableMetadataFields.stream()
						.allMatch(field -> properties.subList(1, properties.size()).contains(METADATA_PREFIX + field))
					&& this.distanceType.name.equalsIgnoreCase(config.get("vector.similarity_function").asString())
					&& (this.embeddingDimension == UNKNOWN_DIMENSIONS || dimensions.isNull()
							|| dimensions.asInt() == this.embeddingDimension);
			Assert.state(compatible, "Vector index '" + this.indexNameNotSanitized
					+ "' is incompatible with the SEARCH configuration. Create a new index with the configured "
					+ "label, embedding property, similarity function, dimensions and filterableMetadataFields, "
					+ "then select it with indexName. Existing indexes are not migrated automatically. Found: "
					+ index.asMap());
		}
	}

	/**
	 * The size of the stored vectors.
	 * <p>
	 * The size comes from the configured {@code embeddingDimension} if set, otherwise
	 * from the {@code vector.dimensions} option of the vector index, including an index
	 * this store just created. An index without that option accepts vectors of any size.
	 * A failed read or a missing index leaves the size unknown, and the index is read
	 * again on the next call. Only a successful read is cached, so a store has to be
	 * rebuilt after the index is recreated with a different size.
	 * @return the known dimension, {@code 0} for any size, or {@code -1} when unknown
	 */
	private int vectorDimensions() {
		if (this.embeddingDimension > 0) {
			return this.embeddingDimension;
		}
		int cached = this.resolvedVectorDimensions;
		if (cached != UNKNOWN_DIMENSIONS) {
			return cached;
		}
		try {
			Value dimensions = readIndexDimensions();
			if (dimensions != null) {
				return cacheDimensions(dimensions);
			}
		}
		catch (RuntimeException ex) {
			logger.debug("Could not read the vector dimensions from the vector index", ex);
		}
		return UNKNOWN_DIMENSIONS;
	}

	/**
	 * Reads the {@code vector.dimensions} option of the vector index.
	 * @return the option, which is a null value when the index has none, or {@code null}
	 * when there is no such index
	 */
	private @Nullable Value readIndexDimensions() {
		var statement = """
				SHOW VECTOR INDEXES YIELD name, options WHERE name = $name
				RETURN options['indexConfig']['vector.dimensions'] AS dimensions""";
		try (var session = this.driver.session(this.sessionConfig)) {
			List<Value> rows = session.executeRead(
					tx -> tx.run(statement, Map.of("name", this.indexNameNotSanitized)).list(r -> r.get("dimensions")));
			return rows.isEmpty() ? null : rows.get(0);
		}
	}

	private int cacheDimensions(Value dimensions) {
		int resolved = dimensions.isNull() ? ANY_DIMENSIONS : dimensions.asInt();
		this.resolvedVectorDimensions = resolved;
		return resolved;
	}

	private Map<String, Object> documentToRecord(Document document, float[] embedding,
			Collection<String> storedMetadataKeys) {

		var row = new HashMap<String, Object>();

		row.put("id", document.getId());

		var properties = new HashMap<String, Object>();
		properties.put(this.textProperty, Objects.requireNonNullElse(document.getText(), ""));

		document.getMetadata().forEach((k, v) -> properties.put(METADATA_PREFIX + k, Values.value(v)));
		// Setting a property to null removes it
		storedMetadataKeys.forEach(key -> properties.putIfAbsent(key, Values.NULL));
		row.put("properties", properties);

		row.put(this.embeddingProperty, Values.value(embedding));
		return row;
	}

	private Document recordToDocument(org.neo4j.driver.Record neoRecord) {
		var node = neoRecord.get("node").asNode();
		var score = neoRecord.get("score").asFloat();
		var metaData = new HashMap<String, Object>();
		metaData.put(DocumentMetadata.DISTANCE.value(), 1 - score);
		node.keys().forEach(key -> {
			if (key.startsWith("metadata.")) {
				metaData.put(key.substring(key.indexOf(".") + 1), node.get(key).asObject());
			}
		});

		return Document.builder()
			.id(node.get(this.idProperty).asString())
			.text(node.get(this.textProperty).asString())
			.metadata(Map.copyOf(metaData))
			.score((double) score)
			.build();
	}

	@Override
	public VectorStoreObservationContext.Builder createObservationContextBuilder(String operationName) {

		VectorStoreObservationContext.Builder builder = VectorStoreObservationContext
			.builder(VectorStoreProvider.NEO4J.value(), operationName)
			.collectionName(this.indexName)
			.similarityMetric(getSimilarityMetric());
		int dimensions = vectorDimensions();
		if (dimensions > 0) {
			builder.dimensions(dimensions);
		}
		return builder;
	}

	private String getSimilarityMetric() {
		if (!SIMILARITY_TYPE_MAPPING.containsKey(this.distanceType)) {
			return this.distanceType.name();
		}
		return SIMILARITY_TYPE_MAPPING.get(this.distanceType).value();
	}

	@Override
	public <T> Optional<T> getNativeClient() {
		@SuppressWarnings("unchecked")
		T client = (T) this.driver;
		return Optional.of(client);
	}

	/**
	 * Strategy used to query the vector index.
	 *
	 * @since 2.1.2
	 */
	public enum SearchStrategy {

		/** The default procedure-based search, with metadata post-filtering. */
		VECTOR_QUERY,

		/** Cypher 25 SEARCH with in-index filtering. Requires Neo4j 2026.01 or later. */
		SEARCH

	}

	/**
	 * An enum to configure the distance function used in the Neo4j vector index.
	 */
	public enum Neo4jDistanceType {

		COSINE("cosine"), EUCLIDEAN("euclidean");

		public final String name;

		Neo4jDistanceType(String name) {
			this.name = name;
		}

	}

	public static Builder builder(Driver driver, EmbeddingModel embeddingModel) {
		return new Builder(driver, embeddingModel);
	}

	public static class Builder extends AbstractVectorStoreBuilder<Builder> {

		private final Driver driver;

		private SessionConfig sessionConfig = SessionConfig.defaultConfig();

		private Optional<Integer> embeddingDimension = Optional.empty();

		private Neo4jDistanceType distanceType = Neo4jDistanceType.COSINE;

		private String label = DEFAULT_LABEL;

		private String embeddingProperty = DEFAULT_EMBEDDING_PROPERTY;

		private String indexName = DEFAULT_INDEX_NAME;

		private String idProperty = DEFAULT_ID_PROPERTY;

		private String textProperty = DEFAULT_TEXT_PROPERTY;

		private String constraintName = DEFAULT_CONSTRAINT_NAME;

		private boolean initializeSchema = false;

		private SearchStrategy searchStrategy = SearchStrategy.VECTOR_QUERY;

		private List<String> filterableMetadataFields = List.of();

		private FilterExpressionConverter filterExpressionConverter = new Neo4jVectorFilterExpressionConverter();

		private Builder(Driver driver, EmbeddingModel embeddingModel) {
			super(embeddingModel);
			Assert.notNull(driver, "Neo4j driver must not be null");
			this.driver = driver;
		}

		/**
		 * Sets the database name. When provided and not blank, creates a session config
		 * for that database.
		 * @param databaseName the database name to use
		 * @return the builder instance
		 */
		public Builder databaseName(String databaseName) {
			if (StringUtils.hasText(databaseName)) {
				this.sessionConfig = SessionConfig.forDatabase(databaseName);
			}
			return this;
		}

		/**
		 * Sets the session configuration directly.
		 * @param sessionConfig the session configuration to use
		 * @return the builder instance
		 */
		public Builder sessionConfig(SessionConfig sessionConfig) {
			this.sessionConfig = sessionConfig;
			return this;
		}

		/**
		 * Sets the embedding dimension. Must be positive.
		 * @param dimension the dimension of the embedding
		 * @return the builder instance
		 * @throws IllegalArgumentException if dimension is less than 1
		 */
		public Builder embeddingDimension(int dimension) {
			Assert.isTrue(dimension >= 1, "Dimension has to be positive");
			this.embeddingDimension = Optional.of(dimension);
			return this;
		}

		/**
		 * Sets the distance type for index storage and queries.
		 * @param distanceType the distance type to use
		 * @return the builder instance
		 * @throws IllegalArgumentException if distanceType is null
		 */
		public Builder distanceType(Neo4jDistanceType distanceType) {
			Assert.notNull(distanceType, "Distance type may not be null");
			this.distanceType = distanceType;
			return this;
		}

		/**
		 * Sets the label for document nodes.
		 * @param label the label to use
		 * @return the builder instance
		 */
		public Builder label(String label) {
			if (StringUtils.hasText(label)) {
				this.label = label;
			}
			return this;
		}

		/**
		 * Sets the property name for storing embeddings.
		 * @param embeddingProperty the property name to use
		 * @return the builder instance
		 */
		public Builder embeddingProperty(String embeddingProperty) {
			if (StringUtils.hasText(embeddingProperty)) {
				this.embeddingProperty = embeddingProperty;
			}
			return this;
		}

		/**
		 * Sets the name of the vector index.
		 * @param indexName the index name to use
		 * @return the builder instance
		 */
		public Builder indexName(String indexName) {
			if (StringUtils.hasText(indexName)) {
				this.indexName = indexName;
			}
			return this;
		}

		/**
		 * Sets the property name for document IDs.
		 * @param idProperty the property name to use
		 * @return the builder instance
		 */
		public Builder idProperty(String idProperty) {
			if (StringUtils.hasText(idProperty)) {
				this.idProperty = idProperty;
			}
			return this;
		}

		/**
		 * Sets the property name for text-content.
		 * @param textProperty the text property to use
		 * @return the builder instance
		 */
		public Builder textProperty(String textProperty) {
			if (StringUtils.hasText(textProperty)) {
				this.textProperty = textProperty;
			}
			return this;
		}

		/**
		 * Sets the name of the unique constraint.
		 * @param constraintName the constraint name to use
		 * @return the builder instance
		 */
		public Builder constraintName(String constraintName) {
			if (StringUtils.hasText(constraintName)) {
				this.constraintName = constraintName;
			}
			return this;
		}

		/**
		 * Sets whether to initialize the schema.
		 * @param initializeSchema true to initialize schema, false otherwise
		 * @return the builder instance
		 */
		public Builder initializeSchema(boolean initializeSchema) {
			this.initializeSchema = initializeSchema;
			return this;
		}

		/**
		 * Sets the {@link FilterExpressionConverter} to use when converting filter
		 * expressions to Neo4j Cypher queries. Defaults to
		 * {@link Neo4jVectorFilterExpressionConverter}.
		 * @param filterExpressionConverter the filter expression converter to use
		 * @return the builder instance
		 */
		public Builder filterExpressionConverter(FilterExpressionConverter filterExpressionConverter) {
			Assert.notNull(filterExpressionConverter, "FilterExpressionConverter must not be null");
			this.filterExpressionConverter = filterExpressionConverter;
			return this;
		}

		/**
		 * Sets the vector index query strategy. Defaults to
		 * {@link SearchStrategy#VECTOR_QUERY}. The {@link SearchStrategy#SEARCH} strategy
		 * requires Neo4j 2026.01 or later and does not fall back to post-filtering for
		 * unsupported expressions or indexes.
		 * @param searchStrategy the query strategy
		 * @return this builder
		 * @since 2.1.2
		 */
		public Builder searchStrategy(SearchStrategy searchStrategy) {
			Assert.notNull(searchStrategy, "Search strategy must not be null");
			this.searchStrategy = searchStrategy;
			return this;
		}

		/**
		 * Sets the metadata keys included in the vector index for SEARCH filtering. Use
		 * logical keys, such as {@code category}, without the {@code metadata.} prefix.
		 * Requires {@link SearchStrategy#SEARCH}. Existing indexes are not migrated;
		 * externally managed indexes must already include these properties.
		 * @param fields the metadata keys, empty by default
		 * @return this builder
		 * @since 2.1.2
		 */
		public Builder filterableMetadataFields(List<String> fields) {
			Assert.notNull(fields, "Filterable metadata fields must not be null");
			fields.forEach(field -> {
				Assert.hasText(field, "Filterable metadata fields must not contain blank keys");
				SchemaNames.sanitize(METADATA_PREFIX + field, true).orElseThrow();
			});
			this.filterableMetadataFields = fields.stream().distinct().toList();
			return this;
		}

		@Override
		public Neo4jVectorStore build() {
			return new Neo4jVectorStore(this);
		}

	}

	/**
	 * A search query and its parameters, except for the query embedding.
	 */
	private record SearchStatement(String query, Map<String, Object> parameters) {
	}

}
