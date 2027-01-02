/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.pgvector;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import javax.sql.DataSource;

import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.containers.wait.strategy.WaitAllStrategy;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.test.vectorstore.AbstractVectorStoreUpsertTests;
import org.springframework.ai.test.vectorstore.FixedDimensionEmbeddingModel;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore.PgIndexType;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Upsert verification for {@link PgVectorStore}, running the shared
 * {@link AbstractVectorStoreUpsertTests} suite.
 * <p>
 * Unlike {@link PgVectorStoreIT}, this test needs no {@code OPENAI_API_KEY}:
 * {@code doUpsert} never embeds, and read-back only needs a query vector, so a tiny
 * deterministic local {@link EmbeddingModel} is wired instead of a hosted one. Only
 * Testcontainers Postgres is required.
 *
 * @author Soby Chacko
 * @since 2.1.0
 */
@Testcontainers
public class PgVectorStoreUpsertIT extends AbstractVectorStoreUpsertTests {

	private static final int EMBEDDING_DIMENSIONS = 4;

	// Smaller than MULTI_BATCH_ENTRY_COUNT so the multi-entry upsert genuinely spans
	// several write batches, exercising positional pairing across batch boundaries.
	private static final int MAX_DOCUMENT_BATCH_SIZE = 5;

	@Container
	@SuppressWarnings("resource")
	static PostgreSQLContainer<?> postgresContainer = new PostgreSQLContainer<>(PgVectorImage.DEFAULT_IMAGE)
		.withUsername("postgres")
		.withPassword("postgres")
		.waitingFor(new WaitAllStrategy()
			.withStrategy(Wait.forLogMessage(".*database system is ready to accept connections.*\\s", 2))
			.withStrategy(Wait.forListeningPort()));

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withUserConfiguration(TestApplication.class);

	@Override
	protected void executeTest(Consumer<VectorStore> testFunction) {
		this.contextRunner.run(context -> {
			VectorStore vectorStore = context.getBean(VectorStore.class);
			testFunction.accept(vectorStore);
		});
	}

	@Override
	protected int embeddingDimensions() {
		return EMBEDDING_DIMENSIONS;
	}

	@Override
	protected VectorStore createStoreOverExistingSchema(VectorStore schemaOwner, EmbeddingModel embeddingModel) {
		JdbcTemplate jdbcTemplate = schemaOwner.<JdbcTemplate>getNativeClient().orElseThrow();
		return PgVectorStore.builder(jdbcTemplate, embeddingModel)
			.maxDocumentBatchSize(MAX_DOCUMENT_BATCH_SIZE)
			.build();
	}

	@Override
	protected VectorStore createStoreWithConfiguredDimensions(VectorStore schemaOwner, EmbeddingModel embeddingModel,
			int dimensions) {
		JdbcTemplate jdbcTemplate = schemaOwner.<JdbcTemplate>getNativeClient().orElseThrow();
		PgVectorStore store = PgVectorStore.builder(jdbcTemplate, embeddingModel)
			.vectorTableName("upsert_configured_dimensions")
			.dimensions(dimensions)
			.initializeSchema(true)
			.removeExistingVectorStoreTable(true)
			.build();
		store.afterPropertiesSet();
		return store;
	}

	@Test
	void filterOnlySearchReturnsMatchingDocumentsInIdOrder() {
		executeTest(vectorStore -> {
			vectorStore.upsert(List.of(embeddedDocument(new UUID(0, 3).toString(), "third", Map.of("tag", "book")),
					embeddedDocument(new UUID(0, 1).toString(), "first", Map.of("tag", "article")),
					embeddedDocument(new UUID(0, 2).toString(), "second", Map.of("tag", "book"))));

			var request = SearchRequest.builder().query("").filterExpression("tag == 'book'").topK(1).build();
			assertThat(vectorStore.similaritySearch(request)).singleElement().satisfies(document -> {
				assertThat(document.getText()).isEqualTo("second");
				assertThat(document.getMetadata()).containsEntry("tag", "book").containsEntry("distance", 0.0f);
				assertThat(document.getScore()).isEqualTo(1.0);
			});
		});
	}

	@Test
	void upsertIntoExistingMixedCaseTableWithoutEmbeddingModel() {
		executeTest(vectorStore -> {
			JdbcTemplate jdbcTemplate = vectorStore.<JdbcTemplate>getNativeClient().orElseThrow();
			// Postgres stores the unquoted name as upsert_mixedcase, so the lookup has to
			// fold the configured name the same way to find the table.
			String tableName = "Upsert_MixedCase";
			PgVectorStore.builder(jdbcTemplate, new FixedDimensionEmbeddingModel(EMBEDDING_DIMENSIONS))
				.vectorTableName(tableName)
				.dimensions(EMBEDDING_DIMENSIONS)
				.initializeSchema(true)
				.removeExistingVectorStoreTable(true)
				.build()
				.afterPropertiesSet();

			CallCountingEmbeddingModel embeddingModel = new CallCountingEmbeddingModel(EMBEDDING_DIMENSIONS);
			PgVectorStore writer = PgVectorStore.builder(jdbcTemplate, embeddingModel)
				.vectorTableName(tableName)
				.build();

			writer.upsert(List.of(embeddedDocument(UUID.randomUUID().toString(), "mixed case", Map.of("tag", "m"))));
			assertWrongDimensionRejected(writer);
			assertThat(embeddingModel.calls()).isZero();
		});
	}

	@Test
	void initializingOverAnExistingTableWithoutEmbeddingModel() {
		executeTest(vectorStore -> {
			JdbcTemplate jdbcTemplate = vectorStore.<JdbcTemplate>getNativeClient().orElseThrow();
			CallCountingEmbeddingModel embeddingModel = new CallCountingEmbeddingModel(EMBEDDING_DIMENSIONS);

			// The shared store has already created the default table, with the default
			// settings an application would start up with.
			PgVectorStore store = PgVectorStore.builder(jdbcTemplate, embeddingModel).initializeSchema(true).build();
			store.afterPropertiesSet();

			store.upsert(List.of(embeddedDocument(UUID.randomUUID().toString(), "existing", Map.of("tag", "e"))));
			assertWrongDimensionRejected(store);
			assertThat(embeddingModel.calls()).isZero();
		});
	}

	@Test
	void columnWithoutDeclaredSizeAcceptsAnyVectorSize() {
		executeTest(vectorStore -> {
			JdbcTemplate jdbcTemplate = vectorStore.<JdbcTemplate>getNativeClient().orElseThrow();
			jdbcTemplate.execute("DROP TABLE IF EXISTS upsert_unconstrained");
			jdbcTemplate.execute("""
					CREATE TABLE upsert_unconstrained (
						id uuid PRIMARY KEY,
						content text,
						metadata json,
						embedding vector
					)
					""");

			// The model reports a different size than the vectors written, which must
			// not matter for a column that accepts any size.
			CallCountingEmbeddingModel embeddingModel = new CallCountingEmbeddingModel(EMBEDDING_DIMENSIONS + 3);
			PgVectorStore store = PgVectorStore.builder(jdbcTemplate, embeddingModel)
				.vectorTableName("upsert_unconstrained")
				.build();

			store.upsert(List.of(embeddedDocument(UUID.randomUUID().toString(), "unconstrained", Map.of("tag", "u"))));

			assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM upsert_unconstrained", Integer.class))
				.isEqualTo(1);
			assertThat(embeddingModel.calls()).isZero();
		});
	}

	@SpringBootConfiguration
	@EnableAutoConfiguration(exclude = DataSourceAutoConfiguration.class)
	public static class TestApplication {

		@Bean
		public VectorStore vectorStore(JdbcTemplate jdbcTemplate, EmbeddingModel embeddingModel) {
			return PgVectorStore.builder(jdbcTemplate, embeddingModel)
				.dimensions(EMBEDDING_DIMENSIONS)
				.maxDocumentBatchSize(MAX_DOCUMENT_BATCH_SIZE)
				.initializeSchema(true)
				.indexType(PgIndexType.HNSW)
				.removeExistingVectorStoreTable(true)
				.build();
		}

		@Bean
		public JdbcTemplate myJdbcTemplate(DataSource dataSource) {
			return new JdbcTemplate(dataSource);
		}

		@Bean
		public DataSourceProperties dataSourceProperties() {
			DataSourceProperties properties = new DataSourceProperties();
			properties.setUrl(postgresContainer.getJdbcUrl());
			properties.setUsername(postgresContainer.getUsername());
			properties.setPassword(postgresContainer.getPassword());
			return properties;
		}

		@Bean
		public HikariDataSource dataSource(DataSourceProperties dataSourceProperties) {
			return dataSourceProperties.initializeDataSourceBuilder().type(HikariDataSource.class).build();
		}

		@Bean
		public EmbeddingModel embeddingModel() {
			return new FixedDimensionEmbeddingModel(EMBEDDING_DIMENSIONS);
		}

	}

}
