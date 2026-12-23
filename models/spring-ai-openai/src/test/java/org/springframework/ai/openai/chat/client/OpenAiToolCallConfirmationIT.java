/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.openai.chat.client;

import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.test.chat.client.advisor.AbstractToolCallConfirmationIT;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Tool call confirmation with OpenAI, a provider that returns tool call ids.
 *
 * @author Christian Tzolov
 */
@SpringBootTest(classes = OpenAiToolCallConfirmationIT.TestConfiguration.class)
@EnabledIfEnvironmentVariable(named = "OPENAI_API_KEY", matches = ".+")
class OpenAiToolCallConfirmationIT extends AbstractToolCallConfirmationIT {

	@Override
	protected ChatModel getChatModel() {
		return OpenAiChatModel.builder()
			.options(OpenAiChatOptions.builder()
				.apiKey(System.getenv("OPENAI_API_KEY"))
				.model(OpenAiChatOptions.DEFAULT_CHAT_MODEL)
				.build())
			.build();
	}

	@SpringBootConfiguration
	public static class TestConfiguration {

	}

}
