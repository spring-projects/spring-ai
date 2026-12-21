/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.openai.chat;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;

/**
 * @author Christian Tzolov
 */
@SpringBootTest(classes = OpenAiChatModelAdditionalHttpHeadersIT.Config.class)
@EnabledIfEnvironmentVariable(named = "OPENAI_API_KEY", matches = ".+")
public class OpenAiChatModelAdditionalHttpHeadersIT {

	@Autowired
	private OpenAiChatModel openAiChatModel;

	@Test
	void additionalApiKeyHeader() {

		assertThatThrownBy(() -> this.openAiChatModel.call("Tell me a joke")).isInstanceOf(RuntimeException.class);

		// Use the additional headers to override the Api Key.
		// Mind that you have to prefix the Api Key with the "Bearer " prefix.
		OpenAiChatOptions options = OpenAiChatOptions.builder()
			.customHeaders(Map.of("Authorization", "Bearer " + System.getenv("OPENAI_API_KEY")))
			.build();

		ChatResponse response = this.openAiChatModel.call(new Prompt("Tell me a joke", options));

		assertThat(response).isNotNull();
	}

	@SpringBootConfiguration
	static class Config {

		@Bean
		public OpenAiChatModel openAiClient() {
			return OpenAiChatModel.builder()
				.options(org.springframework.ai.openai.OpenAiChatOptions.builder()
					.apiKey("Invalid API Key")
					.model(org.springframework.ai.openai.OpenAiChatOptions.DEFAULT_CHAT_MODEL)
					.build())
				.build();
		}

	}

}
