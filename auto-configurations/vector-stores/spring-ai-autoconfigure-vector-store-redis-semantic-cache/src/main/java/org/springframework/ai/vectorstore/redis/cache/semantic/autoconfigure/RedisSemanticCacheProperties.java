/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.redis.cache.semantic.autoconfigure;

import java.time.Duration;

import org.jspecify.annotations.Nullable;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for Redis semantic cache.
 *
 * @author Brian Sam-Bodden
 * @author Eddú Meléndez
 */
@ConfigurationProperties(prefix = "spring.ai.vectorstore.redis.semantic-cache")
public class RedisSemanticCacheProperties {

	private static final double DEFAULT_SIMILARITY_THRESHOLD = 0.95;

	/**
	 * Enable the Redis semantic cache.
	 */
	private boolean enabled = true;

	/**
	 * Similarity threshold for matching cached responses (0.0 to 1.0). Higher values mean
	 * stricter matching.
	 */
	private double similarityThreshold = DEFAULT_SIMILARITY_THRESHOLD;

	/**
	 * Name of the Redis search index.
	 */
	private String indexName = "semantic-cache-index";

	/**
	 * Key prefix for Redis semantic cache entries.
	 */
	private String prefix = "semantic-cache:";

	/**
	 * Time-to-live of the responses cached by the semantic cache advisor. By default,
	 * cached responses never expire.
	 */
	private @Nullable Duration ttl;

	public boolean isEnabled() {
		return this.enabled;
	}

	public void setEnabled(boolean enabled) {
		this.enabled = enabled;
	}

	public double getSimilarityThreshold() {
		return this.similarityThreshold;
	}

	public void setSimilarityThreshold(double similarityThreshold) {
		this.similarityThreshold = similarityThreshold;
	}

	public String getIndexName() {
		return this.indexName;
	}

	public void setIndexName(String indexName) {
		this.indexName = indexName;
	}

	public String getPrefix() {
		return this.prefix;
	}

	public void setPrefix(String prefix) {
		this.prefix = prefix;
	}

	public @Nullable Duration getTtl() {
		return this.ttl;
	}

	public void setTtl(@Nullable Duration ttl) {
		this.ttl = ttl;
	}

}
