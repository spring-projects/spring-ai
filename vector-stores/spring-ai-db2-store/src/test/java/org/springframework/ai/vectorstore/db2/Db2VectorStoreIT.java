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

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.EmbeddedDocument;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

@EnabledIfEnvironmentVariable(named = "DB2_JDBC_URL", matches = ".+")
@EnabledIfEnvironmentVariable(named = "DB2_USERNAME", matches = ".+")
@EnabledIfEnvironmentVariable(named = "DB2_PASSWORD", matches = ".+")
class Db2VectorStoreIT {

	private final String tableName = "VECTOR_TEST_" + UUID.randomUUID().toString().replace("-", "");

	private final JdbcTemplate jdbcTemplate = new JdbcTemplate(new DriverManagerDataSource(
			System.getenv("DB2_JDBC_URL"), System.getenv("DB2_USERNAME"), System.getenv("DB2_PASSWORD")));

	private final EmbeddingModel embeddingModel = mock(EmbeddingModel.class);

	private final Db2VectorStore store = Db2VectorStore.builder(this.jdbcTemplate, this.embeddingModel)
		.tableName(this.tableName)
		.dimensions(3)
		.initializeSchema(true)
		.build();

	@BeforeEach
	void createTable() {
		this.store.afterPropertiesSet();
	}

	@AfterEach
	void dropTable() {
		this.jdbcTemplate.execute("DROP TABLE IF EXISTS " + this.tableName);
	}

	@Test
	void addsSearchesAndDeletesDocuments() {
		Document news = new Document("news", "News", Map.of("category", "news", "year", 2026));
		Document guide = new Document("guide", "Guide",
				Map.of("category", "guide", "year", 2024, "author's.name", "O'Brien"));
		List<Document> documents = List.of(news, guide);
		given(this.embeddingModel.embed(eq(documents), any(), any()))
			.willReturn(List.of(new float[] { 1, 0, 0 }, new float[] { 0, 1, 0 }));
		given(this.embeddingModel.embed("news")).willReturn(new float[] { 1, 0, 0 });

		this.store.add(documents);

		assertThat(this.store.similaritySearch(SearchRequest.builder().query("news").similarityThreshold(1).build()))
			.extracting(Document::getId)
			.containsExactly("news");
		assertThat(this.store.similaritySearch(new float[] { 1, 0, 0 },
				SearchRequest.builder().topK(1).filterExpression("year < 2026").build()))
			.extracting(Document::getId)
			.containsExactly("guide");

		this.store.delete(List.of("news"));
		this.store.delete(new FilterExpressionBuilder().eq("author's.name", "O'Brien").build());

		assertThat(this.store.similaritySearch(SearchRequest.builder().query("news").build())).isEmpty();
	}

	@Test
	@EnabledIfEnvironmentVariable(named = "DB2_TEST_VECTOR_INDEX", matches = "true")
	void searchesWithNativeVectorIndexEnabled() {
		this.store.upsert(
				List.of(new EmbeddedDocument(new Document("indexed", "Indexed", Map.of()), new float[] { 1, 0, 0 })));
		this.jdbcTemplate.execute("CREATE VECTOR INDEX " + this.tableName + "_IDX ON " + this.tableName
				+ " (embedding) WITH DISTANCE COSINE");
		var indexedStore = Db2VectorStore.builder(this.jdbcTemplate, this.embeddingModel)
			.tableName(this.tableName)
			.dimensions(3)
			.approximateSearch(true)
			.build();

		assertThat(indexedStore.similaritySearch(new float[] { 1, 0, 0 }, SearchRequest.builder().topK(1).build()))
			.extracting(Document::getId)
			.containsExactly("indexed");
	}

	@Test
	void replacesStoredContentMetadataAndEmbedding() {
		this.store.upsert(List
			.of(new EmbeddedDocument(new Document("same-id", "Before", Map.of("old", true)), new float[] { 1, 0, 0 })));
		this.store.upsert(List
			.of(new EmbeddedDocument(new Document("same-id", "After", Map.of("new", true)), new float[] { 0, 1, 0 })));

		assertThat(this.store.similaritySearch(new float[] { 0, 1, 0 },
				SearchRequest.builder().similarityThreshold(1).build()))
			.singleElement()
			.satisfies(result -> {
				assertThat(result.getText()).isEqualTo("After");
				assertThat(result.getMetadata()).containsOnlyKeys("new");
			});
	}

}
