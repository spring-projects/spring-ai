/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.redis.cache.semantic;

import redis.clients.jedis.RedisClient;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.redis.RedisVectorStore;
import org.springframework.ai.vectorstore.redis.RedisVectorStore.MetadataField;

/**
 * Helper utility for creating and configuring Redis-based vector stores for semantic
 * caching.
 *
 * @author Brian Sam-Bodden
 * @author Yanming Zhou
 */
public final class RedisVectorStoreHelper {

	private static final String DEFAULT_INDEX_NAME = "semantic-cache-idx";

	private static final String DEFAULT_PREFIX = "semantic-cache:";

	private RedisVectorStoreHelper() {
		// Utility class - prevent instantiation
	}

	/**
	 * Creates a pre-configured RedisVectorStore suitable for semantic caching.
	 * @param jedisClient The Redis client to use
	 * @param embeddingModel The embedding model to use for vectorization
	 * @return A configured RedisVectorStore instance
	 */
	public static RedisVectorStore createVectorStore(RedisClient jedisClient, EmbeddingModel embeddingModel) {
		return createVectorStore(jedisClient, embeddingModel, DEFAULT_INDEX_NAME, DEFAULT_PREFIX);
	}

	/**
	 * Creates a pre-configured RedisVectorStore with custom index name and prefix.
	 * @param jedisClient The Redis client to use
	 * @param embeddingModel The embedding model to use for vectorization
	 * @param indexName The name of the search index to create
	 * @param prefix The key prefix to use for Redis documents
	 * @return A configured RedisVectorStore instance
	 */
	public static RedisVectorStore createVectorStore(RedisClient jedisClient, EmbeddingModel embeddingModel,
			String indexName, String prefix) {
		RedisVectorStore vectorStore = RedisVectorStore.builder(jedisClient, embeddingModel)
			.indexName(indexName)
			.prefix(prefix)
			.metadataFields(MetadataField.text("response"), MetadataField.text("response_text"),
					MetadataField.numeric("ttl"))
			.initializeSchema(true)
			.build();

		vectorStore.afterPropertiesSet();
		return vectorStore;
	}

}
