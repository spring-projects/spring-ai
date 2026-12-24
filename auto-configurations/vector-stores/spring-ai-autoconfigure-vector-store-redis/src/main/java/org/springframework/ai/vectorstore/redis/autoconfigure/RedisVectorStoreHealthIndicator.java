/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.redis.autoconfigure;

import java.util.Map;

import redis.clients.jedis.RedisClient;
import redis.clients.jedis.exceptions.JedisDataException;

import org.springframework.boot.health.contributor.AbstractHealthIndicator;
import org.springframework.boot.health.contributor.Health;
import org.springframework.util.Assert;

/**
 * {@link AbstractHealthIndicator Health indicator} for Redis vector store.
 * <p>
 * Verifies that the configured RediSearch index metadata can be read using
 * {@code FT.INFO}. This check does not execute a vector search or invoke an embedding
 * model.
 * <p>
 * The index name is resolved from {@link RedisVectorStoreProperties}; a custom store's
 * builder index name cannot be inferred. This check does not validate vector schema,
 * vector dimensions, document data, or query results.
 *
 * @author Haoyu Ma
 * @since 2.1.2
 */
public class RedisVectorStoreHealthIndicator extends AbstractHealthIndicator {

	private final RedisClient redisClient;

	private final String indexName;

	/**
	 * Creates an instance with the store's native client and the configured index name.
	 * @param redisClient the store's native Redis client
	 * @param indexName the name of the index whose metadata will be read
	 * @since 2.1.2
	 */
	public RedisVectorStoreHealthIndicator(RedisClient redisClient, String indexName) {
		super("Redis vector store health check failed");
		Assert.notNull(redisClient, "RedisClient must not be null");
		Assert.hasText(indexName, "IndexName must not be empty");
		this.redisClient = redisClient;
		this.indexName = indexName;
	}

	@Override
	protected void doHealthCheck(Health.Builder builder) throws Exception {
		try {
			Map<String, Object> indexInfo = this.redisClient.ftInfo(this.indexName);
			builder.up().withDetail("indexName", this.indexName).withDetail("database", "redis");
			Object numDocs = indexInfo.get("num_docs");
			if (numDocs != null) {
				builder.withDetail("numDocs", numDocs);
			}
		}
		catch (JedisDataException ex) {
			String errorMessage = (ex.getMessage() != null) ? ex.getMessage() : ex.getClass().getSimpleName();
			builder.down()
				.withDetail("reason", "Redis vector index metadata is not available")
				.withDetail("indexName", this.indexName)
				.withDetail("error", errorMessage);
		}
	}

}
