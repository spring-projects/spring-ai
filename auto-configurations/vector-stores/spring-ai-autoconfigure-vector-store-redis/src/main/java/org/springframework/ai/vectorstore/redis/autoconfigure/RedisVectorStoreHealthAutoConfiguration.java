/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.redis.autoconfigure;

import redis.clients.jedis.RedisClient;

import org.springframework.ai.vectorstore.redis.RedisVectorStore;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnSingleCandidate;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.health.autoconfigure.contributor.ConditionalOnEnabledHealthIndicator;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.context.annotation.Bean;
import org.springframework.util.StringUtils;

/**
 * {@link AutoConfiguration Auto-configuration} for {@link RedisVectorStore} health
 * indicator.
 *
 * @author Haoyu Ma
 * @since 2.1.2
 */
@AutoConfiguration(after = RedisVectorStoreAutoConfiguration.class)
@ConditionalOnClass({ RedisVectorStore.class, RedisClient.class, HealthIndicator.class })
@ConditionalOnSingleCandidate(RedisVectorStore.class)
@ConditionalOnEnabledHealthIndicator("redisvector")
@EnableConfigurationProperties(RedisVectorStoreProperties.class)
public class RedisVectorStoreHealthAutoConfiguration {

	/**
	 * Creates a health indicator using the store's native client. The index name is read
	 * from properties, with blank values falling back to
	 * {@link RedisVectorStore#DEFAULT_INDEX_NAME}. A custom store's builder index name is
	 * not introspected.
	 * @param redisVectorStore the Redis vector store
	 * @param properties the Redis vector store configuration properties
	 * @return the Redis vector store health indicator
	 * @since 2.1.2
	 */
	@Bean
	@ConditionalOnMissingBean(name = "redisvectorHealthIndicator")
	public HealthIndicator redisvectorHealthIndicator(RedisVectorStore redisVectorStore,
			RedisVectorStoreProperties properties) {
		return new RedisVectorStoreHealthIndicator(redisVectorStore.getJedisClient(), determineIndexName(properties));
	}

	private static String determineIndexName(RedisVectorStoreProperties properties) {
		return StringUtils.hasText(properties.getIndexName()) ? properties.getIndexName()
				: RedisVectorStore.DEFAULT_INDEX_NAME;
	}

}
