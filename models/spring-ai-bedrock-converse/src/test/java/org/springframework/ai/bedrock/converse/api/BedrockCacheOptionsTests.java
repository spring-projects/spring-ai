/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.bedrock.converse.api;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@link BedrockCacheOptions}.
 *
 * @author Soby Chacko
 */
class BedrockCacheOptionsTests {

	@Test
	void defaultsAreSane() {
		BedrockCacheOptions options = BedrockCacheOptions.builder().build();
		assertThat(options.getStrategy()).isEqualTo(BedrockCacheStrategy.NONE);
		assertThat(options.isMultiBlockSystemCaching()).isFalse();
		assertThat(options.isCacheToolResults()).isFalse();
	}

	@Test
	void builderSetsStrategy() {
		BedrockCacheOptions options = BedrockCacheOptions.builder().strategy(BedrockCacheStrategy.SYSTEM_ONLY).build();
		assertThat(options.getStrategy()).isEqualTo(BedrockCacheStrategy.SYSTEM_ONLY);
	}

	@Test
	void multiBlockSystemCachingDefaultsToFalse() {
		BedrockCacheOptions options = BedrockCacheOptions.builder().build();
		assertThat(options.isMultiBlockSystemCaching()).isFalse();
	}

	@Test
	void builderEnablesMultiBlockSystemCaching() {
		BedrockCacheOptions options = BedrockCacheOptions.builder()
			.strategy(BedrockCacheStrategy.SYSTEM_ONLY)
			.multiBlockSystemCaching(true)
			.build();
		assertThat(options.isMultiBlockSystemCaching()).isTrue();
	}

	@Test
	void builderEnablesToolResultCaching() {
		BedrockCacheOptions options = BedrockCacheOptions.builder()
			.strategy(BedrockCacheStrategy.CONVERSATION_HISTORY)
			.cacheToolResults(true)
			.build();
		assertThat(options.isCacheToolResults()).isTrue();
	}

}
