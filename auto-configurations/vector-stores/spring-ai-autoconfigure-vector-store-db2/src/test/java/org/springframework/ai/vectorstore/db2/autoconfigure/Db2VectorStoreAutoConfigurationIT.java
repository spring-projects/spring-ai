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

package org.springframework.ai.vectorstore.db2.autoconfigure;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import io.micrometer.observation.tck.TestObservationRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.db2.Db2Container;
import org.testcontainers.utility.DockerImageName;

import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.ai.observation.conventions.VectorStoreProvider;
import org.springframework.ai.test.vectorstore.ObservationTestUtil;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.db2.Db2VectorStore;
import org.springframework.ai.vectorstore.observation.VectorStoreObservationContext;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.JdbcTemplateAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link Db2VectorStoreAutoConfiguration} against a real IBM Db2.
 * <p>
 * If {@code DB2_JDBC_URL}, {@code DB2_USER} and {@code DB2_PASSWORD} are set, that
 * database is used; otherwise a Db2 container is started with Testcontainers (Docker and
 * IBM license acceptance required).
 *
 * @author Spring AI contributors
 */
class Db2VectorStoreAutoConfigurationIT {

	private static final int DIMENSIONS = 32;

	private static Db2Container container;

	private static String url;

	private static String user;

	private static String password;

	private String table;

	private ApplicationContextRunner contextRunner;

	@BeforeEach
	void setUp() {
		synchronized (Db2VectorStoreAutoConfigurationIT.class) {
			if (url == null) {
				url = System.getenv("DB2_JDBC_URL");
				user = System.getenv("DB2_USER");
				password = System.getenv("DB2_PASSWORD");
				if (url == null || user == null || password == null) {
					container = new Db2Container(DockerImageName.parse("icr.io/db2_community/db2:12.1.6.0"))
						.acceptLicense();
					container.start();
					url = container.getJdbcUrl();
					user = container.getUsername();
					password = container.getPassword();
				}
			}
		}
		this.table = "AC_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
		this.contextRunner = new ApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(Db2VectorStoreAutoConfiguration.class,
					JdbcTemplateAutoConfiguration.class, DataSourceAutoConfiguration.class))
			.withUserConfiguration(Config.class)
			.withPropertyValues("spring.ai.vectorstore.db2.initialize-schema=true",
					"spring.ai.vectorstore.db2.table-name=" + this.table,
					"spring.ai.vectorstore.db2.dimensions=" + DIMENSIONS, "spring.datasource.url=" + url,
					"spring.datasource.username=" + user, "spring.datasource.password=" + password,
					"spring.datasource.driver-class-name=com.ibm.db2.jcc.DB2Driver");
	}

	@AfterEach
	void dropTable() {
		this.contextRunner
			.run(context -> context.getBean(JdbcTemplate.class).execute("DROP TABLE IF EXISTS " + this.table));
	}

	@Test
	void addSearchAndDelete() {
		this.contextRunner.run(context -> {
			VectorStore vectorStore = context.getBean(VectorStore.class);
			assertThat(vectorStore).isInstanceOf(Db2VectorStore.class);
			TestObservationRegistry registry = context.getBean(TestObservationRegistry.class);

			List<Document> documents = List.of(
					new Document("1", "Spring AI works with IBM Db2 vectors", Map.of("topic", "db")),
					new Document("2", "A recipe for tomato soup", Map.of("topic", "food")));
			vectorStore.add(documents);
			ObservationTestUtil.assertObservationRegistry(registry, VectorStoreProvider.DB2,
					VectorStoreObservationContext.Operation.ADD);
			registry.clear();

			List<Document> results = vectorStore
				.similaritySearch(SearchRequest.builder().query("Db2 vectors").topK(1).build());
			assertThat(results).hasSize(1);
			assertThat(results.get(0).getId()).isEqualTo("1");
			assertThat(results.get(0).getMetadata()).containsKeys("topic", "distance");
			ObservationTestUtil.assertObservationRegistry(registry, VectorStoreProvider.DB2,
					VectorStoreObservationContext.Operation.QUERY);
			registry.clear();

			vectorStore.delete(List.of("1", "2"));
			ObservationTestUtil.assertObservationRegistry(registry, VectorStoreProvider.DB2,
					VectorStoreObservationContext.Operation.DELETE);
			assertThat(vectorStore.similaritySearch("Db2 vectors")).isEmpty();
		});
	}

	@Test
	void propertiesAreAppliedToTheStore() {
		this.contextRunner.withPropertyValues("spring.ai.vectorstore.db2.distance-type=EUCLIDEAN").run(context -> {
			Db2VectorStore store = context.getBean(Db2VectorStore.class);
			assertThat(store.getDistanceType()).isEqualTo(Db2VectorStore.Db2DistanceType.EUCLIDEAN);
			assertThat(store.createObservationContextBuilder("add").build().getCollectionName()).isEqualTo(this.table);
			Integer length = context.getBean(JdbcTemplate.class)
				.queryForObject("SELECT LENGTH FROM SYSCAT.COLUMNS WHERE TABSCHEMA = CURRENT SCHEMA AND TABNAME = ? "
						+ "AND COLNAME = 'EMBEDDING'", Integer.class, this.table.toUpperCase(Locale.ROOT));
			assertThat(length).isEqualTo(DIMENSIONS);
		});
	}

	@Test
	void autoConfigurationDisabledWhenTypeIsNone() {
		this.contextRunner.withPropertyValues("spring.ai.vectorstore.type=none").run(context -> {
			assertThat(context.getBeansOfType(Db2VectorStoreProperties.class)).isEmpty();
			assertThat(context.getBeansOfType(Db2VectorStore.class)).isEmpty();
			assertThat(context.getBeansOfType(VectorStore.class)).isEmpty();
		});
	}

	@Test
	void autoConfigurationEnabledByDefaultAndForTypeDb2() {
		this.contextRunner
			.run(context -> assertThat(context.getBean(VectorStore.class)).isInstanceOf(Db2VectorStore.class));
		this.contextRunner.withPropertyValues("spring.ai.vectorstore.type=db2")
			.run(context -> assertThat(context.getBean(VectorStore.class)).isInstanceOf(Db2VectorStore.class));
	}

	@Test
	void notActivatedForAnotherStoreType() {
		this.contextRunner.withPropertyValues("spring.ai.vectorstore.type=oracle")
			.run(context -> assertThat(context.getBeansOfType(Db2VectorStore.class)).isEmpty());
	}

	@Test
	void userDefinedVectorStoreBacksOffTheAutoConfiguredOne() {
		this.contextRunner.withUserConfiguration(CustomStoreConfig.class).run(context -> {
			assertThat(context.getBeansOfType(Db2VectorStore.class)).hasSize(1);
			assertThat(context.getBean(Db2VectorStore.class).getDistanceType())
				.isEqualTo(Db2VectorStore.Db2DistanceType.DOT);
		});
	}

	@Configuration(proxyBeanMethods = false)
	static class Config {

		@Bean
		TestObservationRegistry observationRegistry() {
			return TestObservationRegistry.create();
		}

		@Bean
		EmbeddingModel embeddingModel() {
			return new BagOfWordsEmbeddingModel(DIMENSIONS);
		}

	}

	@Configuration(proxyBeanMethods = false)
	static class CustomStoreConfig {

		@Bean
		Db2VectorStore customStore(JdbcTemplate jdbcTemplate, EmbeddingModel embeddingModel) {
			return Db2VectorStore.builder(jdbcTemplate, embeddingModel)
				.distanceType(Db2VectorStore.Db2DistanceType.DOT)
				.dimensions(DIMENSIONS)
				.build();
		}

	}

	/** Deterministic hashing embedding model; no download and no API key needed. */
	static final class BagOfWordsEmbeddingModel implements EmbeddingModel {

		private final int dimensions;

		BagOfWordsEmbeddingModel(int dimensions) {
			this.dimensions = dimensions;
		}

		@Override
		public float[] embed(Document document) {
			return embed(document.getText() != null ? document.getText() : "");
		}

		@Override
		public float[] embed(String text) {
			float[] vector = new float[this.dimensions];
			for (String word : text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+")) {
				if (!word.isEmpty()) {
					vector[Math.floorMod(word.hashCode(), this.dimensions)] += 1f;
				}
			}
			vector[0] += 0.001f;
			double norm = 0;
			for (float v : vector) {
				norm += v * v;
			}
			float scale = (float) (1 / Math.sqrt(norm));
			for (int i = 0; i < vector.length; i++) {
				vector[i] *= scale;
			}
			return vector;
		}

		@Override
		public EmbeddingResponse call(EmbeddingRequest request) {
			List<Embedding> embeddings = new ArrayList<>();
			for (int i = 0; i < request.getInstructions().size(); i++) {
				embeddings.add(new Embedding(embed(request.getInstructions().get(i)), i));
			}
			return new EmbeddingResponse(embeddings);
		}

		@Override
		public int dimensions() {
			return this.dimensions;
		}

	}

}
