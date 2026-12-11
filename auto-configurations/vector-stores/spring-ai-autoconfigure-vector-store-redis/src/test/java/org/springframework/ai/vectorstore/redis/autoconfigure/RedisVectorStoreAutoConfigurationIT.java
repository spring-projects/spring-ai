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

package org.springframework.ai.vectorstore.redis.autoconfigure;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.redis.testcontainers.RedisStackContainer;
import io.micrometer.observation.tck.TestObservationRegistry;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.containers.wait.strategy.WaitAllStrategy;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.observation.conventions.VectorStoreProvider;
import org.springframework.ai.test.vectorstore.ObservationTestUtil;
import org.springframework.ai.transformers.TransformersEmbeddingModel;
import org.springframework.ai.util.ResourceUtils;
import org.springframework.ai.vectorstore.EmbeddedDocument;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.observation.VectorStoreObservationContext;
import org.springframework.ai.vectorstore.redis.RedisVectorStore;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.data.redis.autoconfigure.DataRedisAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * @author Julien Ruaux
 * @author Eddú Meléndez
 * @author Soby Chacko
 * @author Christian Tzolov
 * @author Thomas Vitale
 * @author Brian Sam-Bodden
 */
@Testcontainers
class RedisVectorStoreAutoConfigurationIT {

	@Container
	static RedisStackContainer redisContainer = new RedisStackContainer(
			RedisStackContainer.DEFAULT_IMAGE_NAME.withTag(RedisStackContainer.DEFAULT_TAG))
		.waitingFor(new WaitAllStrategy().withStrategy(Wait.forLogMessage(".*Ready to accept connections.*\\s", 1))
			.withStrategy(Wait.forListeningPort())
			.withStartupTimeout(Duration.ofSeconds(60)));

	// Use host and port explicitly since getRedisURI() might not be consistent
	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withConfiguration(
				AutoConfigurations.of(DataRedisAutoConfiguration.class, RedisVectorStoreAutoConfiguration.class))
		.withUserConfiguration(Config.class)
		.withPropertyValues("spring.data.redis.host=" + redisContainer.getHost(),
				"spring.data.redis.port=" + redisContainer.getFirstMappedPort())
		.withPropertyValues("spring.ai.vectorstore.redis.initialize-schema=true")
		.withPropertyValues("spring.ai.vectorstore.redis.index=myIdx")
		.withPropertyValues("spring.ai.vectorstore.redis.prefix=doc:")
		.withPropertyValues("spring.data.redis.client-type=jedis");

	List<Document> documents = List.of(
			new Document(ResourceUtils.getText("classpath:/test/data/spring.ai.txt"), Map.of("spring", "great")),
			new Document(ResourceUtils.getText("classpath:/test/data/time.shelter.txt")), new Document(
					ResourceUtils.getText("classpath:/test/data/great.depression.txt"), Map.of("depression", "bad")));

	@Test
	void addAndSearch() {
		this.contextRunner.run(context -> {
			VectorStore vectorStore = context.getBean(VectorStore.class);
			TestObservationRegistry observationRegistry = context.getBean(TestObservationRegistry.class);

			vectorStore.add(this.documents);

			ObservationTestUtil.assertObservationRegistry(observationRegistry, VectorStoreProvider.REDIS,
					VectorStoreObservationContext.Operation.ADD);
			observationRegistry.clear();

			List<Document> results = vectorStore
				.similaritySearch(SearchRequest.builder().query("Spring").topK(1).build());

			assertThat(results).hasSize(1);
			Document resultDoc = results.get(0);
			assertThat(resultDoc.getId()).isEqualTo(this.documents.get(0).getId());
			assertThat(resultDoc.getText()).contains(
					"Spring AI provides abstractions that serve as the foundation for developing AI applications.");

			ObservationTestUtil.assertObservationRegistry(observationRegistry, VectorStoreProvider.REDIS,
					VectorStoreObservationContext.Operation.QUERY);
			observationRegistry.clear();

			// Remove all documents from the store
			vectorStore.delete(this.documents.stream().map(doc -> doc.getId()).toList());

			ObservationTestUtil.assertObservationRegistry(observationRegistry, VectorStoreProvider.REDIS,
					VectorStoreObservationContext.Operation.DELETE);
			observationRegistry.clear();

			results = vectorStore.similaritySearch(SearchRequest.builder().query("Spring").topK(1).build());
			assertThat(results).isEmpty();
		});
	}

	@Test
	public void autoConfigurationDisabledWhenTypeIsNone() {
		this.contextRunner.withPropertyValues("spring.ai.vectorstore.type=none").run(context -> {
			assertThat(context.getBeansOfType(RedisVectorStoreProperties.class)).isEmpty();
			assertThat(context.getBeansOfType(RedisVectorStore.class)).isEmpty();
			assertThat(context.getBeansOfType(VectorStore.class)).isEmpty();
		});
	}

	@Test
	public void autoConfigurationEnabledByDefault() {
		this.contextRunner.run(context -> {
			assertThat(context.getBeansOfType(RedisVectorStoreProperties.class)).isNotEmpty();
			assertThat(context.getBeansOfType(VectorStore.class)).isNotEmpty();
			assertThat(context.getBean(VectorStore.class)).isInstanceOf(RedisVectorStore.class);
		});
	}

	@Test
	public void autoConfigurationEnabledWhenTypeIsRedis() {
		this.contextRunner.withPropertyValues("spring.ai.vectorstore.type=redis").run(context -> {
			assertThat(context.getBeansOfType(RedisVectorStoreProperties.class)).isNotEmpty();
			assertThat(context.getBeansOfType(VectorStore.class)).isNotEmpty();
			assertThat(context.getBean(VectorStore.class)).isInstanceOf(RedisVectorStore.class);
		});
	}

	@Test
	void customMetadataFieldsAreApplied() {
		this.contextRunner.withUserConfiguration(MetadataFieldsConfig.class)
			.withPropertyValues("spring.ai.vectorstore.redis.index-name=metadata-fields-index")
			.run(context -> {
				VectorStore vectorStore = context.getBean(VectorStore.class);
				Document document = new Document("Custom metadata", Map.of("conversationId", "conversation-1"));

				vectorStore.add(List.of(document));

				List<Document> results = vectorStore.similaritySearch(SearchRequest.builder()
					.query("metadata")
					.filterExpression("conversationId == 'conversation-1'")
					.build());
				assertThat(results).extracting(Document::getId).contains(document.getId());
			});
	}

	@Test
	void dimensionsPropertyReachesTheStore() {
		// The test embedding model produces 384-dimension vectors, so an expected size of
		// 7 can only come from the property.
		this.contextRunner
			.withPropertyValues("spring.ai.vectorstore.redis.index-name=dimensions-from-property",
					"spring.ai.vectorstore.redis.prefix=dimensions:", "spring.ai.vectorstore.redis.dimensions=7")
			.run(context -> {
				VectorStore vectorStore = context.getBean(VectorStore.class);
				EmbeddedDocument wrongSize = new EmbeddedDocument(
						new Document(UUID.randomUUID().toString(), "wrong size", Map.of()), new float[8]);
				assertThatIllegalArgumentException().isThrownBy(() -> vectorStore.upsert(List.of(wrongSize)))
					.withMessageContaining("expects dimension 7");
			});
	}

	@Configuration(proxyBeanMethods = false)
	static class Config {

		@Bean
		public TestObservationRegistry observationRegistry() {
			return TestObservationRegistry.create();
		}

		@Bean
		public EmbeddingModel embeddingModel() {
			return new TransformersEmbeddingModel();
		}

	}

	@Configuration(proxyBeanMethods = false)
	static class MetadataFieldsConfig {

		@Bean
		List<RedisVectorStore.MetadataField> metadataFields() {
			return List.of(RedisVectorStore.MetadataField.tag("conversationId"));
		}

	}

}
