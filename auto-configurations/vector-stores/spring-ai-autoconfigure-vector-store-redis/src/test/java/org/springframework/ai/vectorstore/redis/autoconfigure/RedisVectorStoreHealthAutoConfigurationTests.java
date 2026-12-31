/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.redis.autoconfigure;

import java.util.Map;

import org.junit.jupiter.api.Test;
import redis.clients.jedis.RedisClient;
import redis.clients.jedis.exceptions.JedisConnectionException;
import redis.clients.jedis.exceptions.JedisDataException;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.redis.RedisVectorStore;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.data.redis.autoconfigure.DataRedisAutoConfiguration;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.boot.health.contributor.Status;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link RedisVectorStoreHealthAutoConfiguration}.
 *
 * @author Haoyu Ma
 */
class RedisVectorStoreHealthAutoConfigurationTests {

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withConfiguration(AutoConfigurations.of(RedisVectorStoreHealthAutoConfiguration.class));

	private ApplicationContextRunner withStore() {
		return this.contextRunner.withUserConfiguration(MockBeansConfiguration.class);
	}

	@Test
	void healthIndicatorRegisteredWhenRedisVectorStorePresent() {
		withStore().run(context -> assertThat(context).hasSingleBean(RedisVectorStoreHealthIndicator.class));
	}

	@Test
	void healthIndicatorReportsUpUsingConfiguredIndexName() {
		withStore().withPropertyValues("spring.ai.vectorstore.redis.index-name=custom-index").run(context -> {
			RedisClient redisClient = context.getBean(RedisClient.class);
			when(redisClient.ftInfo("custom-index")).thenReturn(Map.of("num_docs", 0L));

			Health health = context.getBean(RedisVectorStoreHealthIndicator.class).health();

			assertThat(health.getStatus()).isEqualTo(Status.UP);
			assertThat(health.getDetails()).containsEntry("indexName", "custom-index")
				.containsEntry("database", "redis")
				.containsEntry("numDocs", 0L);
			verify(redisClient).ftInfo("custom-index");
		});
	}

	@Test
	void healthIndicatorReportsDownWhenIndexMetadataNotAvailable() {
		withStore().run(context -> {
			RedisClient redisClient = context.getBean(RedisClient.class);
			when(redisClient.ftInfo("default-index")).thenThrow(new JedisDataException("Unknown index name"));

			Health health = context.getBean(RedisVectorStoreHealthIndicator.class).health();

			assertThat(health.getStatus()).isEqualTo(Status.DOWN);
			assertThat(health.getDetails()).containsEntry("reason", "Redis vector index metadata is not available")
				.containsEntry("indexName", "default-index")
				.containsEntry("error", "Unknown index name");
		});
	}

	@Test
	void healthIndicatorReportsDownOnClientException() {
		withStore().run(context -> {
			RedisClient redisClient = context.getBean(RedisClient.class);
			when(redisClient.ftInfo("default-index")).thenThrow(new JedisConnectionException("Connection refused"));

			Health health = context.getBean(RedisVectorStoreHealthIndicator.class).health();

			assertThat(health.getStatus()).isEqualTo(Status.DOWN);
			assertThat(health.getDetails().get("error").toString()).contains("JedisConnectionException")
				.contains("Connection refused");
		});
	}

	@Test
	void healthIndicatorNotRegisteredWhenDisabled() {
		withStore().withPropertyValues("management.health.redisvector.enabled=false").run(context -> {
			assertThat(context).doesNotHaveBean(RedisVectorStoreHealthIndicator.class);
			assertThat(context).doesNotHaveBean("redisvectorHealthIndicator");
		});
	}

	@Test
	void healthIndicatorBacksOffWhenCustomBeanProvided() {
		withStore().withUserConfiguration(CustomHealthIndicatorConfiguration.class).run(context -> {
			assertThat(context).hasSingleBean(HealthIndicator.class);
			assertThat(context).doesNotHaveBean(RedisVectorStoreHealthIndicator.class);
			HealthIndicator indicator = context.getBean(HealthIndicator.class);
			assertThat(indicator.health().getStatus()).isEqualTo(Status.UNKNOWN);
		});
	}

	@Test
	void healthIndicatorNotRegisteredWhenRedisVectorStoreMissing() {
		this.contextRunner.run(context -> {
			assertThat(context).doesNotHaveBean(RedisVectorStoreHealthIndicator.class);
			assertThat(context).doesNotHaveBean("redisvectorHealthIndicator");
		});
	}

	@Test
	void healthIndicatorUsesBuilderDefaultWhenIndexNameIsBlank() {
		withStore().withPropertyValues("spring.ai.vectorstore.redis.index-name=").run(context -> {
			RedisClient redisClient = context.getBean(RedisClient.class);
			when(redisClient.ftInfo(RedisVectorStore.DEFAULT_INDEX_NAME)).thenReturn(Map.of("num_docs", 0L));

			Health health = context.getBean(RedisVectorStoreHealthIndicator.class).health();

			assertThat(health.getStatus()).isEqualTo(Status.UP);
			assertThat(health.getDetails()).containsEntry("indexName", RedisVectorStore.DEFAULT_INDEX_NAME);
		});
	}

	@Test
	void healthIndicatorRegisteredWithDefaultStoreAutoConfigurationWhenIndexNameIsBlank() {
		new ApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(DataRedisAutoConfiguration.class,
					RedisVectorStoreAutoConfiguration.class, RedisVectorStoreHealthAutoConfiguration.class))
			.withBean(EmbeddingModel.class, () -> mock(EmbeddingModel.class))
			.withPropertyValues("spring.ai.vectorstore.redis.index-name=",
					"spring.ai.vectorstore.redis.initialize-schema=false", "spring.ai.vectorstore.redis.dimensions=2",
					"spring.data.redis.client-type=jedis")
			.run(context -> {
				assertThat(context).hasSingleBean(RedisVectorStore.class);
				assertThat(context).hasSingleBean(RedisVectorStoreHealthIndicator.class);
			});
	}

	@Test
	void healthIndicatorNotRegisteredWhenMultipleStoresHaveNoPrimaryCandidate() {
		this.contextRunner.withBean("storeOne", RedisVectorStore.class, () -> mock(RedisVectorStore.class))
			.withBean("storeTwo", RedisVectorStore.class, () -> mock(RedisVectorStore.class))
			.run(context -> {
				assertThat(context).doesNotHaveBean(RedisVectorStoreHealthIndicator.class);
				assertThat(context).doesNotHaveBean("redisvectorHealthIndicator");
			});
	}

	@Configuration(proxyBeanMethods = false)
	static class MockBeansConfiguration {

		@Bean
		RedisClient redisClient() {
			return mock(RedisClient.class);
		}

		@Bean
		RedisVectorStore redisVectorStore(RedisClient redisClient) {
			RedisVectorStore redisVectorStore = mock(RedisVectorStore.class);
			when(redisVectorStore.getJedisClient()).thenReturn(redisClient);
			return redisVectorStore;
		}

	}

	@Configuration(proxyBeanMethods = false)
	static class CustomHealthIndicatorConfiguration {

		@Bean(name = "redisvectorHealthIndicator")
		HealthIndicator redisvectorHealthIndicator() {
			return () -> Health.unknown().build();
		}

	}

}
