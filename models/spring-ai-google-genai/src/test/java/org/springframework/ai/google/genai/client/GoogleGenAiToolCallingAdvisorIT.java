/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.google.genai.client;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import com.google.genai.Client;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import reactor.core.publisher.Flux;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.google.genai.GoogleGenAiChatModel;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.springframework.ai.test.chat.client.advisor.AbstractToolCallingAdvisorIT;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link ToolCallingAdvisor} functionality.
 *
 * @author Christian Tzolov
 * @author Sebastien Deleuze
 */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "GOOGLE_CLOUD_PROJECT", matches = ".+")
class GoogleGenAiToolCallingAdvisorIT extends AbstractToolCallingAdvisorIT {

	@Test
	@Disabled
	void streamWithDefaultAdvisorConfiguration1() {

		var chatClient = ChatClient.builder(getChatModel()).build();

		Flux<String> response = chatClient.prompt()
			.user("What's the weather like in San Francisco, Tokyo, and Paris in Celsius?")
			.tools(createWeatherToolCallback())
			.stream()
			.content();

		List<String> chunks = response.collectList().block();
		String content = Objects.requireNonNull(chunks).stream().collect(Collectors.joining());

		assertThat(content).contains("30", "10", "15");
	}

	@Override
	protected ChatModel getChatModel() {

		GoogleGenAiChatModel.ChatModel model = GoogleGenAiChatModel.ChatModel.GEMINI_3_1_PRO_PREVIEW;

		String projectId = System.getenv("GOOGLE_CLOUD_PROJECT");
		String location = "global";
		var genAiClient = Client.builder().project(projectId).location(location).vertexAI(true).build();

		return GoogleGenAiChatModel.builder()
			.genAiClient(genAiClient)
			.options(GoogleGenAiChatOptions.builder().model(model).build())
			.build();

	}

	@SpringBootConfiguration
	public static class TestConfiguration {

	}

}
