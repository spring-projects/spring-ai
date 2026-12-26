/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.bedrock.converse.autoconfigure;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.bedrock.converse.api.BedrockCacheOptions;
import org.springframework.ai.bedrock.converse.api.BedrockCacheStrategy;
import org.springframework.ai.bedrock.converse.api.BedrockCacheTtl;

public class BedrockCacheProperties {

	private @Nullable BedrockCacheStrategy strategy;

	private @Nullable BedrockCacheTtl ttl;

	private boolean cacheToolResults;

	public @Nullable BedrockCacheStrategy getStrategy() {
		return this.strategy;
	}

	public void setStrategy(@Nullable BedrockCacheStrategy strategy) {
		this.strategy = strategy;
	}

	public @Nullable BedrockCacheTtl getTtl() {
		return this.ttl;
	}

	public void setTtl(@Nullable BedrockCacheTtl ttl) {
		this.ttl = ttl;
	}

	public boolean isCacheToolResults() {
		return this.cacheToolResults;
	}

	public void setCacheToolResults(boolean cacheToolResults) {
		this.cacheToolResults = cacheToolResults;
	}

	public BedrockCacheOptions toOptions() {
		return BedrockCacheOptions.builder()
			.strategy(this.strategy)
			.ttl(this.ttl)
			.cacheToolResults(this.cacheToolResults)
			.build();
	}

}
