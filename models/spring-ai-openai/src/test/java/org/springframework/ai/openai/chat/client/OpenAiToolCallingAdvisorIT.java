/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.openai.chat.client;

import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.test.chat.client.advisor.AbstractToolCallingAdvisorIT;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Integration tests for {@link ToolCallingAdvisor} functionality with OpenAI SDK.
 *
 * @author Christian Tzolov
 */
@SpringBootTest(classes = OpenAiToolCallingAdvisorIT.TestConfiguration.class)
@EnabledIfEnvironmentVariable(named = "OPENAI_API_KEY", matches = ".+")
@ActiveProfiles("logging-test")
class OpenAiToolCallingAdvisorIT extends AbstractToolCallingAdvisorIT {

	@Override
	protected ChatModel getChatModel() {
		return OpenAiChatModel.builder()
			.options(org.springframework.ai.openai.OpenAiChatOptions.builder()
				.apiKey(System.getenv("OPENAI_API_KEY"))
				.model(org.springframework.ai.openai.OpenAiChatOptions.DEFAULT_CHAT_MODEL)
				.build())
			.build();
	}

	@SpringBootConfiguration
	public static class TestConfiguration {

	}

}
