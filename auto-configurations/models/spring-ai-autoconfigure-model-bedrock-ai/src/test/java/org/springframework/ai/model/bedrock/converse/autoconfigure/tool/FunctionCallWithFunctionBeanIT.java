/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.bedrock.converse.autoconfigure.tool;

import java.util.List;
import java.util.stream.Collectors;

import io.micrometer.observation.ObservationRegistry;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;

import org.springframework.ai.bedrock.converse.BedrockChatOptions;
import org.springframework.ai.bedrock.converse.BedrockProxyChatModel;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.bedrock.autoconfigure.BedrockTestUtils;
import org.springframework.ai.model.bedrock.autoconfigure.RequiresAwsCredentials;
import org.springframework.ai.model.bedrock.converse.autoconfigure.BedrockConverseProxyChatAutoConfiguration;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.model.tool.autoconfigure.ToolCallingAutoConfiguration;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

@RequiresAwsCredentials
class FunctionCallWithFunctionBeanIT {

	private final ApplicationContextRunner contextRunner = BedrockTestUtils.getContextRunner()
		.withConfiguration(AutoConfigurations.of(BedrockConverseProxyChatAutoConfiguration.class,
				ToolCallingAutoConfiguration.class))
		.withUserConfiguration(Config.class);

	@Test
	void functionCallTest() {

		this.contextRunner
			.withPropertyValues(
					"spring.ai.bedrock.converse.chat.model=" + "us.anthropic.claude-haiku-4-5-20251001-v1:0")
			.run(context -> {

				BedrockProxyChatModel chatModel = context.getBean(BedrockProxyChatModel.class);
				ToolCallingManager toolCallingManager = context.getBean(ToolCallingManager.class);

				var chatClient = ChatClient
					.builder(chatModel, ObservationRegistry.NOOP, null, null,
							ToolCallingAdvisor.builder().toolCallingManager(toolCallingManager))
					.build();

				var userMessage = new UserMessage(
						"What's the weather like in San Francisco, in Paris, France and in Tokyo, Japan? Return the temperature in Celsius.");

				ToolCallback weatherFunction = context.getBean("weatherFunction", ToolCallback.class);
				ToolCallback weatherFunction3 = context.getBean("weatherFunction3", ToolCallback.class);

				ChatResponse response = chatClient
					.prompt(new Prompt(List.of(userMessage),
							BedrockChatOptions.builder().toolCallbacks(weatherFunction).build()))
					.call()
					.chatResponse();

				assertThat(response.getResult().getOutput().getText()).contains("30", "10", "15");

				response = chatClient
					.prompt(new Prompt(List.of(userMessage),
							BedrockChatOptions.builder().toolCallbacks(weatherFunction3).build()))
					.call()
					.chatResponse();

				assertThat(response.getResult().getOutput().getText()).contains("30", "10", "15");
			});
	}

	@Test
	void functionStreamTest() {

		this.contextRunner
			.withPropertyValues(
					"spring.ai.bedrock.converse.chat.model=" + "us.anthropic.claude-haiku-4-5-20251001-v1:0")
			.run(context -> {

				BedrockProxyChatModel chatModel = context.getBean(BedrockProxyChatModel.class);
				ToolCallingManager toolCallingManager = context.getBean(ToolCallingManager.class);

				var chatClient = ChatClient
					.builder(chatModel, ObservationRegistry.NOOP, null, null,
							ToolCallingAdvisor.builder().toolCallingManager(toolCallingManager))
					.build();

				var userMessage = new UserMessage(
						"What's the weather like in San Francisco, in Paris, France and in Tokyo, Japan? Return the temperature in Celsius.");

				ToolCallback weatherFunction = context.getBean("weatherFunction", ToolCallback.class);

				Flux<ChatResponse> responses = chatClient
					.prompt(new Prompt(List.of(userMessage),
							BedrockChatOptions.builder().toolCallbacks(weatherFunction).build()))
					.stream()
					.chatResponse();

				String content = responses.collectList()
					.block()
					.stream()
					.filter(cr -> cr.getResult() != null)
					.map(cr -> cr.getResult().getOutput().getText())
					.collect(Collectors.joining());
				assertThat(content).contains("30", "10", "15");

			});
	}

	@Configuration
	static class Config {

		@Bean
		public ToolCallback weatherFunction() {
			return FunctionToolCallback.builder("weatherFunction", new MockWeatherService())
				.description("Get the weather in location. Return temperature in 36°F or 36°C format.")
				.inputType(MockWeatherService.Request.class)
				.build();
		}

		@Bean
		public ToolCallback weatherFunction3() {
			MockWeatherService weatherService = new MockWeatherService();
			return FunctionToolCallback.builder("weatherFunction3", weatherService::apply)
				.description("Get the weather in location. Return temperature in 36°F or 36°C format.")
				.inputType(MockWeatherService.Request.class)
				.build();
		}

	}

}
