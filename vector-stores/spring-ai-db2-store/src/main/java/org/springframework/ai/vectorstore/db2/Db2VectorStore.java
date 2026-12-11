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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingOptions;
import org.springframework.ai.observation.conventions.VectorStoreSimilarityMetric;
import org.springframework.ai.util.JacksonUtils;
import org.springframework.ai.vectorstore.AbstractVectorStoreBuilder;
import org.springframework.ai.vectorstore.EmbeddedDocument;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.observation.AbstractObservationVectorStore;
import org.springframework.ai.vectorstore.observation.VectorStoreObservationContext;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.util.Assert;

/**
 * JDBC vector store backed by the native VECTOR type in IBM Db2 LUW.
 *
 * @since 2.1.1
 */
public final class Db2VectorStore extends AbstractObservationVectorStore implements InitializingBean {

	/**
	 * Default vector table name.
	 * @since 2.1.1
	 */
	public static final String DEFAULT_TABLE_NAME = "vector_store";

	private static final int MAX_DIMENSIONS = 8168;

	private static final int BATCH_SIZE = 100;

	private final JdbcTemplate jdbcTemplate;

	private final String tableName;

	private final int dimensions;

	private final boolean initializeSchema;

	private final boolean approximateSearch;

	private final Db2FilterExpressionConverter filterConverter = new Db2FilterExpressionConverter();

	private final JsonMapper jsonMapper = JsonMapper.builder()
		.addModules(JacksonUtils.instantiateAvailableModules())
		.build();

	private Db2VectorStore(Builder builder) {
		super(builder);
		this.jdbcTemplate = builder.jdbcTemplate;
		this.tableName = builder.tableName;
		this.dimensions = builder.dimensions;
		this.initializeSchema = builder.initializeSchema;
		this.approximateSearch = builder.approximateSearch;
	}

	/**
	 * Create a builder for a Db2 vector store.
	 * @param jdbcTemplate the JDBC template
	 * @param embeddingModel the model used to embed documents and queries
	 * @return the builder
	 * @since 2.1.1
	 */
	public static Builder builder(JdbcTemplate jdbcTemplate, EmbeddingModel embeddingModel) {
		return new Builder(jdbcTemplate, embeddingModel);
	}

	@Override
	public void afterPropertiesSet() {
		if (this.initializeSchema) {
			int size = (this.dimensions > 0) ? this.dimensions : this.embeddingModel.dimensions();
			validateDimensions(size);
			this.jdbcTemplate.execute("""
					CREATE TABLE IF NOT EXISTS %s (
						id VARCHAR(255) NOT NULL PRIMARY KEY,
						content CLOB(2M) NOT NULL,
						metadata CLOB(2M) NOT NULL,
						embedding VECTOR(%d, FLOAT32) NOT NULL
					) ORGANIZE BY ROW
					""".formatted(this.tableName, size));
		}
	}

	@Override
	public void doAdd(List<Document> documents) {
		if (!documents.isEmpty()) {
			List<float[]> embeddings = this.embeddingModel.embed(documents, EmbeddingOptions.builder().build(),
					this.batchingStrategy);
			writeDocuments(documents, embeddings);
		}
	}

	@Override
	protected boolean supportsUpsert() {
		return true;
	}

	@Override
	protected void doUpsert(List<EmbeddedDocument> entries) {
		writeDocuments(entries.stream().map(EmbeddedDocument::document).toList(),
				entries.stream().map(EmbeddedDocument::embedding).toList());
	}

	private void writeDocuments(List<Document> documents, List<float[]> embeddings) {
		Assert.state(documents.size() == embeddings.size(), "Expected one embedding per document");
		if (documents.isEmpty()) {
			return;
		}
		int size = (this.dimensions > 0) ? this.dimensions : embeddings.get(0).length;
		validateDimensions(size);
		List<String[]> rows = new ArrayList<>(documents.size());
		for (int i = 0; i < documents.size(); i++) {
			Document document = documents.get(i);
			float[] embedding = embeddings.get(i);
			checkDimensions("Embedding at index " + i, embedding.length, size);
			String content = document.getText();
			Assert.notNull(content, "Db2 vector store requires a text document");
			rows.add(new String[] { document.getId(), content,
					this.jsonMapper.writeValueAsString(document.getMetadata()), Arrays.toString(embedding) });
		}
		String sql = """
				MERGE INTO %s AS target
				USING (VALUES (CAST(? AS VARCHAR(255)), CAST(? AS CLOB(2M)),
					CAST(? AS CLOB(2M)), VECTOR(CAST(? AS CLOB(1M)), %d, FLOAT32)))
					AS source (id, content, metadata, embedding)
				ON target.id = source.id
				WHEN MATCHED THEN UPDATE SET content = source.content, metadata = source.metadata,
					embedding = source.embedding
				WHEN NOT MATCHED THEN INSERT (id, content, metadata, embedding)
					VALUES (source.id, source.content, source.metadata, source.embedding)
				""".formatted(this.tableName, size);
		this.jdbcTemplate.batchUpdate(sql, rows, BATCH_SIZE, (statement, row) -> {
			for (int i = 0; i < row.length; i++) {
				statement.setString(i + 1, row[i]);
			}
		});
	}

	@Override
	public void doDelete(List<String> idList) {
		this.jdbcTemplate.batchUpdate("DELETE FROM " + this.tableName + " WHERE id = ?", idList, BATCH_SIZE,
				(statement, id) -> statement.setString(1, id));
	}

	@Override
	protected void doDelete(Filter.Expression expression) {
		this.jdbcTemplate
			.update("DELETE FROM " + this.tableName + " WHERE " + this.filterConverter.convertExpression(expression));
	}

	@Override
	public List<Document> doSimilaritySearch(SearchRequest request) {
		return (request.getTopK() == 0) ? List.of()
				: doSimilaritySearch(this.embeddingModel.embed(request.getQuery()), request);
	}

	@Override
	protected boolean supportsQueryEmbeddingSearch() {
		return true;
	}

	@Override
	protected List<Document> doSimilaritySearch(float[] embedding, SearchRequest request) {
		if (request.getTopK() == 0) {
			return List.of();
		}
		validateDimensions(embedding.length);
		checkDimensions("Query embedding", embedding.length, this.dimensions);
		var expression = request.getFilterExpression();
		String where = (expression != null) ? "WHERE " + this.filterConverter.convertExpression(expression) : "";
		String fetch = (this.approximateSearch && expression == null) ? "FETCH APPROX FIRST" : "FETCH FIRST";
		String sql = """
				SELECT id, content, metadata,
					VECTOR_DISTANCE(embedding, VECTOR(CAST(? AS CLOB(1M)), %d, FLOAT32), COSINE) AS distance
				FROM %s
				%s
				ORDER BY distance
				%s %d ROWS ONLY
				""".formatted(embedding.length, this.tableName, where, fetch, request.getTopK());

		// Filtering by score after top-K is equivalent for exact search since
		// the score decreases monotonically with distance.
		List<Document> results = this.jdbcTemplate.query(sql, (rs, rowNum) -> {
			Map<String, Object> metadata = this.jsonMapper.readValue(rs.getString("metadata"),
					new TypeReference<Map<String, Object>>() {
					});
			double score = Math.max(0.0, Math.min(1.0, 1.0 - rs.getDouble("distance")));
			return Document.builder()
				.id(rs.getString("id"))
				.text(rs.getString("content"))
				.metadata(metadata)
				.score(score)
				.build();
		}, Arrays.toString(embedding));
		return results.stream()
			.filter(document -> Objects.requireNonNull(document.getScore()) >= request.getSimilarityThreshold())
			.toList();
	}

	@Override
	public VectorStoreObservationContext.Builder createObservationContextBuilder(String operationName) {
		var builder = VectorStoreObservationContext.builder("db2", operationName)
			.collectionName(this.tableName)
			.similarityMetric(VectorStoreSimilarityMetric.COSINE.value());
		if (this.dimensions > 0) {
			builder.dimensions(this.dimensions);
		}
		return builder;
	}

	@Override
	@SuppressWarnings("unchecked")
	public <T> Optional<T> getNativeClient() {
		return Optional.of((T) this.jdbcTemplate);
	}

	private static void validateDimensions(int dimensions) {
		Assert.isTrue(dimensions > 0 && dimensions <= MAX_DIMENSIONS,
				"Db2 vector dimensions must be between 1 and " + MAX_DIMENSIONS);
	}

	/**
	 * Builder for {@link Db2VectorStore}.
	 *
	 * @since 2.1.1
	 */
	public static final class Builder extends AbstractVectorStoreBuilder<Builder> {

		private final JdbcTemplate jdbcTemplate;

		private String tableName = DEFAULT_TABLE_NAME;

		private int dimensions;

		private boolean initializeSchema;

		private boolean approximateSearch;

		private Builder(JdbcTemplate jdbcTemplate, EmbeddingModel embeddingModel) {
			super(embeddingModel);
			Assert.notNull(jdbcTemplate, "JdbcTemplate must not be null");
			this.jdbcTemplate = jdbcTemplate;
		}

		/**
		 * Set the unquoted table name, optionally qualified by a schema.
		 * @param tableName the table name
		 * @return this builder
		 * @since 2.1.1
		 */
		public Builder tableName(String tableName) {
			Assert.hasText(tableName, "Table name must not be blank");
			Assert.isTrue(tableName.matches("[a-zA-Z][a-zA-Z0-9_]{0,127}(\\.[a-zA-Z][a-zA-Z0-9_]{0,127})?"),
					"Table name must be an unquoted Db2 identifier, optionally qualified by a schema");
			this.tableName = tableName;
			return this;
		}

		/**
		 * Set the vector dimensions, or zero to infer them.
		 * @param dimensions the number of coordinates
		 * @return this builder
		 * @since 2.1.1
		 */
		public Builder dimensions(int dimensions) {
			if (dimensions != 0) {
				validateDimensions(dimensions);
			}
			this.dimensions = dimensions;
			return this;
		}

		/**
		 * Enable creation of the vector table during initialization.
		 * @param initializeSchema whether to create the table
		 * @return this builder
		 * @since 2.1.1
		 */
		public Builder initializeSchema(boolean initializeSchema) {
			this.initializeSchema = initializeSchema;
			return this;
		}

		/**
		 * Enable approximate search for unfiltered requests on Db2 12.1.5 or later.
		 * @param approximateSearch whether to request approximate search
		 * @return this builder
		 * @since 2.1.1
		 */
		public Builder approximateSearch(boolean approximateSearch) {
			this.approximateSearch = approximateSearch;
			return this;
		}

		@Override
		public Db2VectorStore build() {
			return new Db2VectorStore(this);
		}

	}

}
