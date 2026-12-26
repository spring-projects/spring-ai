/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.anthropic.chat;

import com.anthropic.models.messages.Model;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import org.springframework.ai.anthropic.AnthropicChatModel;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.anthropic.AnthropicTestConfiguration;
import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.test.chat.client.advisor.AbstractToolCallingAdvisorAutoRegistrationIT;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Integration test for auto-registration of {@link ToolCallingAdvisor} with Anthropic
 * chat model.
 *
 * @author Christian Tzolov
 */
@SpringBootTest(classes = AnthropicTestConfiguration.class)
@EnabledIfEnvironmentVariable(named = "ANTHROPIC_API_KEY", matches = ".+")
@ActiveProfiles("logging-test")
class AnthropicToolCallingAdvisorAutoRegistrationIT extends AbstractToolCallingAdvisorAutoRegistrationIT {

	@Override
	protected ChatModel getChatModel() {
		return AnthropicChatModel.builder()
			.options(AnthropicChatOptions.builder()
				.apiKey(System.getenv("ANTHROPIC_API_KEY"))
				.model(Model.CLAUDE_SONNET_4_6.asString())
				.build())
			.build();
	}

	@SpringBootConfiguration
	public static class TestConfiguration {

	}

}
