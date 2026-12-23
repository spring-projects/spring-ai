/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.openai;

import java.util.Map;

import com.openai.models.chat.completions.ChatCompletionCreateParams;
import org.junit.jupiter.api.Test;

import org.springframework.ai.chat.prompt.Prompt;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests to verify that extraBody parameters are correctly passed to the OpenAI SDK
 * builder.
 *
 * @author Ilayaperumal Gopinathan
 *
 */
class OpenAiExtraBodyTests {

	@Test
	void extraBodyIsMappedToAdditionalBodyProperties() {
		// Arrange
		Map<String, Object> extraBodyParams = Map.of("top_k", 50, "repetition_penalty", 1.1, "best_of", 3);

		OpenAiChatOptions options = OpenAiChatOptions.builder().model("test-model").extraBody(extraBodyParams).build();

		Prompt prompt = new Prompt("Test prompt", options);
		OpenAiChatModel chatModel = OpenAiChatModel.builder()
			.openAiClient(org.mockito.Mockito.mock(com.openai.client.OpenAIClient.class))
			.openAiClientAsync(org.mockito.Mockito.mock(com.openai.client.OpenAIClientAsync.class))
			.build();

		// Act
		ChatCompletionCreateParams createParams = chatModel.createRequest(prompt, false);

		// Assert
		assertThat(createParams._additionalBodyProperties()).isNotNull();
		assertThat(createParams._additionalBodyProperties()).containsKeys("top_k", "repetition_penalty", "best_of");
		assertThat(createParams._additionalBodyProperties()).doesNotContainKey("extra_body");

		assertThat(createParams._additionalBodyProperties().get("top_k").asNumber().get()).isEqualTo(50);
		assertThat(createParams._additionalBodyProperties().get("repetition_penalty").asNumber().get()).isEqualTo(1.1);
		assertThat(createParams._additionalBodyProperties().get("best_of").asNumber().get()).isEqualTo(3);
	}

	@Test
	void extraBodyIsNotMappedWhenNullOrEmpty() {
		// Null extra body
		OpenAiChatOptions optionsNull = OpenAiChatOptions.builder().model("test-model").build();

		Prompt promptNull = new Prompt("Test prompt", optionsNull);
		OpenAiChatModel chatModel = OpenAiChatModel.builder()
			.openAiClient(org.mockito.Mockito.mock(com.openai.client.OpenAIClient.class))
			.openAiClientAsync(org.mockito.Mockito.mock(com.openai.client.OpenAIClientAsync.class))
			.build();

		ChatCompletionCreateParams createParamsNull = chatModel.createRequest(promptNull, false);
		assertThat(createParamsNull._additionalBodyProperties()).isEmpty();

		// Empty extra body
		OpenAiChatOptions optionsEmpty = OpenAiChatOptions.builder().model("test-model").extraBody(Map.of()).build();

		Prompt promptEmpty = new Prompt("Test prompt", optionsEmpty);

		ChatCompletionCreateParams createParamsEmpty = chatModel.createRequest(promptEmpty, false);
		assertThat(createParamsEmpty._additionalBodyProperties()).isEmpty();
	}

}
