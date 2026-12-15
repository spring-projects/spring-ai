/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.bedrock.converse;

import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.prompt.Prompt;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link BedrockAssistantMessage}.
 *
 * @author guan xu
 */
class BedrockAssistantMessageTests {

	@Test
	void copyPreservesReasoningContents() {
		List<BedrockReasoningContent> reasoningContents = Collections.singletonList(null);
		BedrockAssistantMessage original = BedrockAssistantMessage.builder()
			.content("hello")
			.reasoningContents(reasoningContents)
			.build();

		BedrockAssistantMessage copy = (BedrockAssistantMessage) original.copy();

		assertThat(copy).isNotSameAs(original);
		assertThat(copy.getReasoningContents()).hasSize(1);
	}

	@Test
	void promptCopyPreservesBedrockAssistantMessage() {
		List<BedrockReasoningContent> reasoningContents = Collections.singletonList(null);
		BedrockAssistantMessage original = BedrockAssistantMessage.builder()
			.content("hello")
			.reasoningContents(reasoningContents)
			.build();

		Prompt copy = new Prompt(List.of(original)).copy();

		Message copied = copy.getInstructions().get(0);
		assertThat(copied).isInstanceOf(BedrockAssistantMessage.class);
		assertThat(((BedrockAssistantMessage) copied).getReasoningContents()).hasSize(1);
	}

}
