/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.metadata;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ChatResponseMetadata}.
 *
 * @author Christian Tzolov
 */
class ChatResponseMetadataTests {

	@Test
	void metadataWithDefaultUsageIsEqual() {
		// EmptyRateLimit and PromptMetadata.empty() compare by identity, so both are
		// shared to show that the default usage alone no longer breaks equality
		RateLimit rateLimit = new EmptyRateLimit();
		PromptMetadata promptMetadata = PromptMetadata.empty();
		var metadata = ChatResponseMetadata.builder()
			.id("chat_1")
			.model("m")
			.rateLimit(rateLimit)
			.promptMetadata(promptMetadata)
			.build();
		var same = ChatResponseMetadata.builder()
			.id("chat_1")
			.model("m")
			.rateLimit(rateLimit)
			.promptMetadata(promptMetadata)
			.build();

		assertThat(metadata).isEqualTo(same).hasSameHashCodeAs(same);
	}

	@Test
	void metadataWithDifferentUsageIsNotEqual() {
		var metadata = ChatResponseMetadata.builder().id("chat_1").build();

		assertThat(metadata)
			.isNotEqualTo(ChatResponseMetadata.builder().id("chat_1").usage(new DefaultUsage(1, 1)).build());
	}

}
