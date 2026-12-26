/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mistralai;

import java.util.Set;

import org.springframework.ai.mistralai.api.MistralAiApi.ChatCompletionRequest.ReasoningEffort;
import org.springframework.ai.mistralai.api.MistralAiApi.ChatModel;
import org.springframework.util.Assert;

/**
 * @author Nicolas Krier
 */
public interface ThinkingModelUtils {

	// @formatter:off
	Set<ChatModel> THINKING_MODELS = Set.of(
			ChatModel.MISTRAL_MEDIUM,
			ChatModel.MISTRAL_SMALL
	);
	// @formatter:on

	static String provideChatModelValue(ChatModel chatModel) {
		verifyChatModelIsReasoning(chatModel);

		return chatModel.getValue();
	}

	static ReasoningEffort provideReasoningEffort(ChatModel chatModel) {
		verifyChatModelIsReasoning(chatModel);

		return ReasoningEffort.HIGH;
	}

	private static void verifyChatModelIsReasoning(ChatModel chatModel) {
		Assert.isTrue(THINKING_MODELS.contains(chatModel), "Only reasoning model is supported!");
	}

}
