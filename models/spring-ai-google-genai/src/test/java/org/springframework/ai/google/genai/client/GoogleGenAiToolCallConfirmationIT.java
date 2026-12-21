/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.google.genai.client;

import com.google.genai.Client;
import com.google.genai.types.HttpOptions;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.google.genai.GoogleGenAiChatModel;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.springframework.ai.test.chat.client.advisor.AbstractToolCallConfirmationIT;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Tool call confirmation with Gemini. Gemini returns function calls without ids, and with
 * thoughts included it attaches a thought signature to them that the next request of the
 * turn must send back: a paused reply that lost it fails when the conversation resumes.
 *
 * @author Christian Tzolov
 */
@SpringBootTest(classes = GoogleGenAiToolCallConfirmationIT.TestConfiguration.class)
@EnabledIfEnvironmentVariable(named = "GOOGLE_API_KEY", matches = ".+")
class GoogleGenAiToolCallConfirmationIT extends AbstractToolCallConfirmationIT {

	@Override
	protected ChatModel getChatModel() {
		Client genAiClient = Client.builder()
			.apiKey(System.getenv("GOOGLE_API_KEY"))
			// The SDK defaults to v1, which has no function calling and no preview
			// models.
			.httpOptions(HttpOptions.builder().apiVersion("v1beta").build())
			.build();
		return GoogleGenAiChatModel.builder()
			.genAiClient(genAiClient)
			.options(GoogleGenAiChatOptions.builder()
				.model(GoogleGenAiChatModel.ChatModel.GEMINI_3_FLASH_PREVIEW)
				.includeThoughts(true)
				.build())
			.build();
	}

	@SpringBootConfiguration
	public static class TestConfiguration {

	}

}
