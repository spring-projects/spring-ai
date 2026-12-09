/*
 * Copyright 2023-present the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.springframework.ai.vectorstore.db2;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.jspecify.annotations.Nullable;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.ai.document.Document;
import org.springframework.ai.document.DocumentMetadata;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingOptions;
import org.springframework.ai.observation.conventions.VectorStoreProvider;
import org.springframework.ai.observation.conventions.VectorStoreSimilarityMetric;
import org.springframework.ai.util.JacksonUtils;
import org.springframework.ai.vectorstore.AbstractVectorStoreBuilder;
import org.springframework.ai.vectorstore.EmbeddedDocument;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.observation.AbstractObservationVectorStore;
import org.springframework.ai.vectorstore.observation.VectorStoreObservationContext;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

/**
 * IBM Db2 vector store using the native {@code VECTOR} data type (Db2 12.1.2+; vector
 * indexes need 12.1.5+) and the {@code VECTOR_DISTANCE} function.
 * <p>
 * Embeddings are stored as {@code VECTOR(n, FLOAT32)}. The IBM JCC driver has no typed
 * binding for {@code VECTOR}, so the vector is bound as its text form {@code [f1,f2,...]}
 * and converted in SQL with {@code VECTOR(CAST(? AS CLOB(1M)), n, FLOAT32)}. The CLOB
 * cast is what allows more than roughly 3000 dimensions. Documents are written with
 * {@code MERGE}, so {@code add} and {@code upsert} replace an existing row with the same
 * id.
 * <p>
 * Metadata is stored as JSON text in a {@code CLOB} and filtered with
 * {@link Db2JsonFilterExpressionConverter}.
 * <p>
 * Scores follow the Spring AI convention {@code score = 1 - distance}:
 * <ul>
 * <li>{@link Db2DistanceType#COSINE}: distance is the cosine distance in [0, 2].</li>
 * <li>{@link Db2DistanceType#EUCLIDEAN}: distance is the Euclidean (L2) distance.</li>
 * <li>{@link Db2DistanceType#DOT}: Db2 returns the negative dot product, so the distance
 * is {@code 1 + VECTOR_DISTANCE(..., DOT)} and the score equals the dot product, as with
 * the pgvector inner-product type.</li>
 * </ul>
 * <p>
 * Table and schema names are validated against a conservative identifier pattern and
 * inlined; every value is passed as a bind parameter.
 * <p>
 * Example: <pre>{@code
 * Db2VectorStore store = Db2VectorStore.builder(jdbcTemplate, embeddingModel)
 *     .dimensions(1536)
 *     .distanceType(Db2VectorStore.Db2DistanceType.COSINE)
 *     .initializeSchema(true)
 *     .build();
 * }</pre>
 *
 * @author Spring AI contributors
 * @since 2.1.1
 */
public class Db2VectorStore extends AbstractObservationVectorStore implements InitializingBean {

	/**
	 * Default table name.
	 */
	public static final String DEFAULT_TABLE_NAME = "vector_store";

	/**
	 * Largest dimension Db2 12.1 accepts for {@code VECTOR(n, FLOAT32)}.
	 */
	public static final int MAX_DIMENSIONS = 8168;

	/**
	 * Default number of documents written per JDBC batch.
	 */
	public static final int DEFAULT_MAX_DOCUMENT_BATCH_SIZE = 1_000;

	private static final Log logger = LogFactory.getLog(Db2VectorStore.class);

	private static final int INVALID_DIMENSIONS = -1;

	private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z_][A-Za-z0-9_]{0,99}");

	private static final String CATALOG_DIMENSIONS_SQL = "SELECT LENGTH FROM SYSCAT.COLUMNS WHERE TABSCHEMA = %s "
			+ "AND TABNAME = ? AND COLNAME = 'EMBEDDING' AND TYPENAME = 'VECTOR'";

	private static final TypeReference<Map<String, Object>> METADATA_TYPE = new TypeReference<>() {
	};

	private final JdbcTemplate jdbcTemplate;

	private final JsonMapper jsonMapper;

	private final @Nullable String schemaName;

	private final String tableName;

	private final String qualifiedTableName;

	private final String vectorIndexName;

	private final int dimensions;

	private final Db2DistanceType distanceType;

	private final boolean initializeSchema;

	private final boolean removeExistingVectorStoreTable;

	private final boolean createVectorIndex;

	private final int maxDocumentBatchSize;

	private final Db2JsonFilterExpressionConverter filterExpressionConverter = new Db2JsonFilterExpressionConverter();

	private volatile int resolvedDimensions = INVALID_DIMENSIONS;

	/**
	 * Create a store from the builder.
	 * @param builder the builder
	 */
	protected Db2VectorStore(Db2VectorStoreBuilder builder) {
		super(builder);
		Assert.notNull(builder.jdbcTemplate, "JdbcTemplate must not be null");
		Assert.isTrue(builder.maxDocumentBatchSize > 0, "maxDocumentBatchSize must be greater than zero");
		if (builder.dimensions != INVALID_DIMENSIONS) {
			checkConfiguredDimensions(builder.dimensions);
		}
		if (builder.createVectorIndex && !builder.distanceType.indexable) {
			throw new IllegalArgumentException(
					"Db2 vector indexes do not support the " + builder.distanceType + " distance type");
		}

		this.jdbcTemplate = builder.jdbcTemplate;
		this.jsonMapper = JsonMapper.builder().addModules(JacksonUtils.instantiateAvailableModules()).build();
		this.tableName = validateIdentifier(
				StringUtils.hasText(builder.vectorTableName) ? builder.vectorTableName.trim() : DEFAULT_TABLE_NAME,
				"Table name");
		this.schemaName = StringUtils.hasText(builder.schemaName)
				? validateIdentifier(builder.schemaName.trim(), "Schema name") : null;
		this.qualifiedTableName = qualify(this.tableName);
		this.vectorIndexName = this.tableName + "_vec_idx";
		this.dimensions = builder.dimensions;
		this.distanceType = builder.distanceType;
		this.initializeSchema = builder.initializeSchema;
		this.removeExistingVectorStoreTable = builder.removeExistingVectorStoreTable;
		this.createVectorIndex = builder.createVectorIndex;
		this.maxDocumentBatchSize = builder.maxDocumentBatchSize;
	}

	/**
	 * Create a builder.
	 * @param jdbcTemplate the template connected to Db2
	 * @param embeddingModel the model used to embed documents and queries
	 * @return the builder
	 */
	public static Db2VectorStoreBuilder builder(JdbcTemplate jdbcTemplate, EmbeddingModel embeddingModel) {
		return new Db2VectorStoreBuilder(jdbcTemplate, embeddingModel);
	}

	/**
	 * Returns the distance type used for similarity search.
	 * @return the distance type
	 */
	public Db2DistanceType getDistanceType() {
		return this.distanceType;
	}

	// ---------------------------------------------------------------------------------
	// Write
	// ---------------------------------------------------------------------------------

	@Override
	public void doAdd(List<Document> documents) {
		List<float[]> embeddings = this.embeddingModel.embed(documents, EmbeddingOptions.builder().build(),
				this.batchingStrategy);
		List<EmbeddedDocument> entries = new ArrayList<>(documents.size());
		for (int i = 0; i < documents.size(); i++) {
			entries.add(new EmbeddedDocument(documents.get(i), embeddings.get(i)));
		}
		writeEntries(entries);
	}

	@Override
	protected boolean supportsUpsert() {
		return true;
	}

	@Override
	protected void doUpsert(List<EmbeddedDocument> entries) {
		writeEntries(entries);
	}

	private void writeEntries(List<EmbeddedDocument> entries) {
		int expected = vectorDimensions();
		for (int i = 0; i < entries.size(); i++) {
			float[] embedding = entries.get(i).embedding();
			checkDimensions("Embedding at index " + i, embedding.length, expected);
			checkUsable(embedding, "Embedding at index " + i);
		}
		for (int from = 0; from < entries.size(); from += this.maxDocumentBatchSize) {
			List<EmbeddedDocument> batch = entries.subList(from,
					Math.min(from + this.maxDocumentBatchSize, entries.size()));
			writeBatch(batch);
		}
	}

	private void writeBatch(List<EmbeddedDocument> batch) {
		// One statement per distinct length so that a mismatch is reported by the
		// dimension check above (when known) or by Db2 (when not), never silently
		// truncated.
		Map<Integer, List<EmbeddedDocument>> byLength = new HashMap<>();
		for (EmbeddedDocument entry : batch) {
			byLength.computeIfAbsent(entry.embedding().length, k -> new ArrayList<>()).add(entry);
		}
		byLength.forEach((length, group) -> {
			String sql = mergeSql(length);
			this.jdbcTemplate.batchUpdate(sql, new BatchPreparedStatementSetter() {

				@Override
				public void setValues(PreparedStatement ps, int i) throws SQLException {
					EmbeddedDocument entry = group.get(i);
					Document document = entry.document();
					ps.setString(1, document.getId());
					ps.setString(2, document.getText() != null ? document.getText() : "");
					ps.setString(3, toJson(document.getMetadata()));
					ps.setString(4, toVectorText(entry.embedding()));
				}

				@Override
				public int getBatchSize() {
					return group.size();
				}
			});
		});
	}

	private String mergeSql(int length) {
		return "MERGE INTO " + this.qualifiedTableName + " t USING (SELECT CAST(? AS VARCHAR(255)) id, "
				+ "CAST(? AS CLOB(1M)) content, CAST(? AS CLOB(1M)) metadata, " + vectorExpression(length)
				+ " embedding FROM SYSIBM.SYSDUMMY1) s ON t.id = s.id "
				+ "WHEN MATCHED THEN UPDATE SET t.content = s.content, t.metadata = s.metadata, "
				+ "t.embedding = s.embedding " + "WHEN NOT MATCHED THEN INSERT (id, content, metadata, embedding) "
				+ "VALUES (s.id, s.content, s.metadata, s.embedding)";
	}

	/**
	 * The SQL that turns one bound text parameter into a {@code VECTOR}.
	 */
	private static String vectorExpression(int length) {
		return "VECTOR(CAST(? AS CLOB(1M)), " + length + ", FLOAT32)";
	}

	private String toJson(Map<String, Object> metadata) {
		return this.jsonMapper.writeValueAsString(metadata);
	}

	/**
	 * Render a vector as the text literal Db2 parses, for example {@code [0.1,0.2]}.
	 * Subnormal values are flushed to zero because Db2 rejects them (SQLCODE -413).
	 * @param embedding the vector
	 * @return the text form
	 */
	static String toVectorText(float[] embedding) {
		StringBuilder text = new StringBuilder(embedding.length * 12 + 2);
		text.append('[');
		for (int i = 0; i < embedding.length; i++) {
			if (i > 0) {
				text.append(',');
			}
			float value = embedding[i];
			text.append(Math.abs(value) < Float.MIN_NORMAL ? "0.0" : Float.toString(value));
		}
		return text.append(']').toString();
	}

	/**
	 * Reject vectors Db2 cannot store or compare: non-finite values, and, for cosine
	 * distance, the zero vector (Db2 fails every cosine query with a division by zero
	 * once such a row exists).
	 */
	private void checkUsable(float[] embedding, String description) {
		boolean allZero = true;
		for (float value : embedding) {
			if (!Float.isFinite(value)) {
				throw new IllegalArgumentException(description + " contains a NaN or infinite value");
			}
			if (Math.abs(value) >= Float.MIN_NORMAL) {
				allZero = false;
			}
		}
		if (allZero && this.distanceType == Db2DistanceType.COSINE) {
			throw new IllegalArgumentException(
					description + " is a zero vector, which Db2 cannot use with the COSINE distance");
		}
	}

	// ---------------------------------------------------------------------------------
	// Delete
	// ---------------------------------------------------------------------------------

	@Override
	public void doDelete(List<String> idList) {
		String sql = "DELETE FROM " + this.qualifiedTableName + " WHERE id = ?";
		this.jdbcTemplate.batchUpdate(sql, new BatchPreparedStatementSetter() {

			@Override
			public void setValues(PreparedStatement ps, int i) throws SQLException {
				ps.setString(1, idList.get(i));
			}

			@Override
			public int getBatchSize() {
				return idList.size();
			}
		});
	}

	@Override
	protected void doDelete(Filter.Expression filterExpression) {
		Db2JsonFilterExpressionConverter.Result filter = this.filterExpressionConverter.convert(filterExpression);
		String sql = "DELETE FROM " + this.qualifiedTableName + " WHERE " + filter.sql();
		this.jdbcTemplate.update(sql, filter.parameters().toArray());
	}

	// ---------------------------------------------------------------------------------
	// Search
	// ---------------------------------------------------------------------------------

	@Override
	public List<Document> doSimilaritySearch(SearchRequest request) {
		if (request.getTopK() <= 0) {
			return List.of();
		}
		return search(this.embeddingModel.embed(request.getQuery()), request);
	}

	@Override
	protected boolean supportsQueryEmbeddingSearch() {
		return true;
	}

	@Override
	protected List<Document> doSimilaritySearch(float[] queryEmbedding, SearchRequest request) {
		if (request.getTopK() <= 0) {
			return List.of();
		}
		return search(queryEmbedding, request);
	}

	private List<Document> search(float[] queryEmbedding, SearchRequest request) {
		checkDimensions("Query embedding", queryEmbedding.length, vectorDimensions());
		checkUsable(queryEmbedding, "Query embedding");
		String queryVector = toVectorText(queryEmbedding);
		String distance = distanceExpression(queryEmbedding.length);

		List<Object> parameters = new ArrayList<>();
		StringBuilder sql = new StringBuilder("SELECT id, content, metadata, ").append(distance)
			.append(" AS distance FROM ")
			.append(this.qualifiedTableName);
		parameters.add(queryVector);

		List<String> predicates = new ArrayList<>();
		double threshold = request.getSimilarityThreshold();
		if (threshold != SearchRequest.SIMILARITY_THRESHOLD_ACCEPT_ALL) {
			predicates.add(distance + " <= ?");
			parameters.add(queryVector);
			parameters.add(1 - threshold);
		}
		Filter.Expression filterExpression = request.getFilterExpression();
		if (filterExpression != null) {
			Db2JsonFilterExpressionConverter.Result filter = this.filterExpressionConverter.convert(filterExpression);
			predicates.add("(" + filter.sql() + ")");
			parameters.addAll(filter.parameters());
		}
		if (!predicates.isEmpty()) {
			sql.append(" WHERE ").append(String.join(" AND ", predicates));
		}
		sql.append(" ORDER BY distance FETCH FIRST ? ROWS ONLY");
		parameters.add(request.getTopK());

		return this.jdbcTemplate.query(sql.toString(), documentRowMapper(), parameters.toArray());
	}

	/**
	 * Distance as defined for Spring AI scoring ({@code score = 1 - distance}).
	 */
	private String distanceExpression(int length) {
		String function = "VECTOR_DISTANCE(embedding, " + vectorExpression(length) + ", " + this.distanceType.keyword
				+ ")";
		return (this.distanceType == Db2DistanceType.DOT) ? "(1 + " + function + ")" : function;
	}

	private RowMapper<Document> documentRowMapper() {
		return (ResultSet rs, int rowNum) -> {
			String id = rs.getString("id");
			String content = rs.getString("content");
			String metadataJson = rs.getString("metadata");
			double distance = rs.getDouble("distance");

			Map<String, Object> metadata = new HashMap<>();
			if (StringUtils.hasText(metadataJson)) {
				metadata.putAll(this.jsonMapper.readValue(metadataJson, METADATA_TYPE));
			}
			if (metadata.containsKey(DocumentMetadata.DISTANCE.value())) {
				logger.warn("Skipping computed similarity distance for document " + id
						+ " because its metadata already contains a '" + DocumentMetadata.DISTANCE.value() + "' key");
			}
			else {
				metadata.put(DocumentMetadata.DISTANCE.value(), (float) distance);
			}
			return Document.builder().id(id).text(content).metadata(metadata).score(1.0 - distance).build();
		};
	}

	// ---------------------------------------------------------------------------------
	// Schema
	// ---------------------------------------------------------------------------------

	@Override
	public void afterPropertiesSet() {
		if (!this.initializeSchema) {
			if (logger.isDebugEnabled()) {
				logger.debug("Skipping the schema initialization for the table: " + this.qualifiedTableName);
			}
			return;
		}
		if (logger.isInfoEnabled()) {
			logger.info("Initializing Db2 vector store schema for table: " + this.qualifiedTableName);
		}
		if (this.removeExistingVectorStoreTable) {
			this.jdbcTemplate.execute("DROP TABLE IF EXISTS " + this.qualifiedTableName);
		}
		int tableDimensions = embeddingDimensions();
		this.jdbcTemplate.execute("CREATE TABLE IF NOT EXISTS " + this.qualifiedTableName
				+ " (id VARCHAR(255) NOT NULL PRIMARY KEY, content CLOB NOT NULL, metadata CLOB NOT NULL, "
				+ "embedding VECTOR(" + tableDimensions + ", FLOAT32) NOT NULL)");
		this.resolvedDimensions = tableDimensions;

		if (this.createVectorIndex && !vectorIndexExists()) {
			String indexName = (this.schemaName != null) ? this.schemaName + "." + this.vectorIndexName
					: this.vectorIndexName;
			this.jdbcTemplate.execute("CREATE VECTOR INDEX " + indexName + " ON " + this.qualifiedTableName
					+ " (embedding) WITH DISTANCE " + this.distanceType.keyword);
		}
	}

	private boolean vectorIndexExists() {
		String schema = (this.schemaName != null) ? this.schemaName.toUpperCase(Locale.ROOT) : null;
		Integer count = (schema != null)
				? this.jdbcTemplate.queryForObject(
						"SELECT COUNT(*) FROM SYSCAT.INDEXES WHERE INDSCHEMA = ? AND INDNAME = ?", Integer.class,
						schema, this.vectorIndexName.toUpperCase(Locale.ROOT))
				: this.jdbcTemplate.queryForObject(
						"SELECT COUNT(*) FROM SYSCAT.INDEXES WHERE INDSCHEMA = CURRENT SCHEMA AND INDNAME = ?",
						Integer.class, this.vectorIndexName.toUpperCase(Locale.ROOT));
		return count != null && count > 0;
	}

	/**
	 * The dimension the table is created with: the configured value, otherwise the
	 * embedding model's.
	 */
	private int embeddingDimensions() {
		if (this.dimensions > 0) {
			return this.dimensions;
		}
		int fromModel;
		try {
			fromModel = this.embeddingModel.dimensions();
		}
		catch (RuntimeException ex) {
			throw new IllegalStateException(
					"Could not determine the embedding dimensions from the embedding model; set 'dimensions' explicitly",
					ex);
		}
		checkConfiguredDimensions(fromModel);
		return fromModel;
	}

	/**
	 * The vector size accepted by the table, or -1 if not known. The configured value
	 * wins; otherwise it is read once from the catalog column of an existing table, so a
	 * store over an existing table never needs to contact the embedding model.
	 */
	private int vectorDimensions() {
		if (this.dimensions > 0) {
			return this.dimensions;
		}
		int cached = this.resolvedDimensions;
		if (cached > 0) {
			return cached;
		}
		try {
			String table = this.tableName.toUpperCase(Locale.ROOT);
			List<@Nullable Integer> lengths;
			if (this.schemaName != null) {
				lengths = this.jdbcTemplate.queryForList(CATALOG_DIMENSIONS_SQL.formatted("?"), Integer.class,
						this.schemaName.toUpperCase(Locale.ROOT), table);
			}
			else {
				lengths = this.jdbcTemplate.queryForList(CATALOG_DIMENSIONS_SQL.formatted("CURRENT SCHEMA"),
						Integer.class, table);
			}
			Integer length = lengths.isEmpty() ? null : lengths.get(0);
			if (length != null && length > 0) {
				this.resolvedDimensions = length;
				return this.resolvedDimensions;
			}
		}
		catch (DataAccessException ex) {
			logger.debug("Could not read the embedding dimensions from the Db2 catalog", ex);
		}
		return INVALID_DIMENSIONS;
	}

	private static void checkConfiguredDimensions(int dimensions) {
		if (dimensions < 1 || dimensions > MAX_DIMENSIONS) {
			throw new IllegalArgumentException(
					"Db2 VECTOR(n, FLOAT32) supports 1 to " + MAX_DIMENSIONS + " dimensions but got " + dimensions);
		}
	}

	private static String validateIdentifier(String name, String label) {
		if (!IDENTIFIER.matcher(name).matches()) {
			throw new IllegalArgumentException(label + " '" + name
					+ "' is invalid: use at most 100 letters, digits and underscores, starting with a letter or underscore");
		}
		return name;
	}

	private String qualify(String table) {
		return (this.schemaName != null) ? this.schemaName + "." + table : table;
	}

	// ---------------------------------------------------------------------------------
	// Observation
	// ---------------------------------------------------------------------------------

	@Override
	public VectorStoreObservationContext.Builder createObservationContextBuilder(String operationName) {
		VectorStoreObservationContext.Builder builder = VectorStoreObservationContext
			.builder(VectorStoreProvider.DB2.value(), operationName)
			.collectionName(this.tableName)
			.similarityMetric(this.distanceType.metric.value());
		if (this.schemaName != null) {
			builder.namespace(this.schemaName);
		}
		int known = vectorDimensions();
		if (known > 0) {
			builder.dimensions(known);
		}
		return builder;
	}

	@Override
	public <T> Optional<T> getNativeClient() {
		@SuppressWarnings("unchecked")
		T client = (T) this.jdbcTemplate;
		return Optional.of(client);
	}

	/**
	 * Distance functions supported by this store. {@code keyword} is the bare keyword Db2
	 * expects as the third argument of {@code VECTOR_DISTANCE}.
	 */
	public enum Db2DistanceType {

		/**
		 * Cosine distance. Supports a vector index.
		 */
		COSINE("COSINE", VectorStoreSimilarityMetric.COSINE, true),

		/**
		 * Euclidean (L2) distance. Supports a vector index.
		 */
		EUCLIDEAN("EUCLIDEAN", VectorStoreSimilarityMetric.EUCLIDEAN, true),

		/**
		 * Dot product; Db2 returns the negated dot product. Db2 has no vector index for
		 * this metric.
		 */
		DOT("DOT", VectorStoreSimilarityMetric.DOT, false);

		private final String keyword;

		private final VectorStoreSimilarityMetric metric;

		private final boolean indexable;

		Db2DistanceType(String keyword, VectorStoreSimilarityMetric metric, boolean indexable) {
			this.keyword = keyword;
			this.metric = metric;
			this.indexable = indexable;
		}

	}

	/**
	 * Builder for {@link Db2VectorStore}.
	 */
	public static final class Db2VectorStoreBuilder extends AbstractVectorStoreBuilder<Db2VectorStoreBuilder> {

		private final JdbcTemplate jdbcTemplate;

		private @Nullable String schemaName;

		private String vectorTableName = DEFAULT_TABLE_NAME;

		private int dimensions = INVALID_DIMENSIONS;

		private Db2DistanceType distanceType = Db2DistanceType.COSINE;

		private boolean initializeSchema;

		private boolean removeExistingVectorStoreTable;

		private boolean createVectorIndex;

		private int maxDocumentBatchSize = DEFAULT_MAX_DOCUMENT_BATCH_SIZE;

		private Db2VectorStoreBuilder(JdbcTemplate jdbcTemplate, EmbeddingModel embeddingModel) {
			super(embeddingModel);
			Assert.notNull(jdbcTemplate, "JdbcTemplate must not be null");
			this.jdbcTemplate = jdbcTemplate;
		}

		/**
		 * Schema of the vector table; defaults to the connection's current schema.
		 * @param schemaName the schema name
		 * @return this builder
		 */
		public Db2VectorStoreBuilder schemaName(@Nullable String schemaName) {
			this.schemaName = schemaName;
			return this;
		}

		/**
		 * Name of the vector table, default {@value Db2VectorStore#DEFAULT_TABLE_NAME}.
		 * @param vectorTableName the table name
		 * @return this builder
		 */
		public Db2VectorStoreBuilder vectorTableName(String vectorTableName) {
			this.vectorTableName = vectorTableName;
			return this;
		}

		/**
		 * Embedding dimensions used when the table is created and to validate vectors.
		 * Defaults to the dimension reported by the embedding model.
		 * @param dimensions between 1 and {@value Db2VectorStore#MAX_DIMENSIONS}
		 * @return this builder
		 */
		public Db2VectorStoreBuilder dimensions(int dimensions) {
			this.dimensions = dimensions;
			return this;
		}

		/**
		 * Distance type used for search, default {@link Db2DistanceType#COSINE}.
		 * @param distanceType the distance type
		 * @return this builder
		 */
		public Db2VectorStoreBuilder distanceType(Db2DistanceType distanceType) {
			Assert.notNull(distanceType, "distanceType must not be null");
			this.distanceType = distanceType;
			return this;
		}

		/**
		 * Whether to create the table (and optional index) on startup.
		 * @param initializeSchema {@code true} to create missing schema objects
		 * @return this builder
		 */
		public Db2VectorStoreBuilder initializeSchema(boolean initializeSchema) {
			this.initializeSchema = initializeSchema;
			return this;
		}

		/**
		 * Whether to drop the table before it is created. Only effective together with
		 * {@link #initializeSchema(boolean)}.
		 * @param removeExistingVectorStoreTable {@code true} to drop the table first
		 * @return this builder
		 */
		public Db2VectorStoreBuilder removeExistingVectorStoreTable(boolean removeExistingVectorStoreTable) {
			this.removeExistingVectorStoreTable = removeExistingVectorStoreTable;
			return this;
		}

		/**
		 * Whether to create a Db2 vector index (approximate search, Db2 12.1.5+ on Linux
		 * x86-64). Not supported with {@link Db2DistanceType#DOT}.
		 * @param createVectorIndex {@code true} to create the index
		 * @return this builder
		 */
		public Db2VectorStoreBuilder createVectorIndex(boolean createVectorIndex) {
			this.createVectorIndex = createVectorIndex;
			return this;
		}

		/**
		 * Number of documents written per JDBC batch.
		 * @param maxDocumentBatchSize a positive batch size
		 * @return this builder
		 */
		public Db2VectorStoreBuilder maxDocumentBatchSize(int maxDocumentBatchSize) {
			this.maxDocumentBatchSize = maxDocumentBatchSize;
			return this;
		}

		@Override
		public Db2VectorStore build() {
			return new Db2VectorStore(this);
		}

	}

}
