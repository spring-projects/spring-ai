/*
 * Copyright 2023-present the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.springframework.ai.openai.chat.proxy;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import reactor.core.publisher.Flux;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.prompt.SystemPromptTemplate;
import org.springframework.ai.model.tool.DefaultToolCallingManager;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.model.tool.ToolExecutionResult;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.Resource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for OpenAI SDK Chat Model using Nodecode as an OpenAI-compatible
 * provider.
 */
@SpringBootTest(classes = NodecodeWithOpenAiChatModelIT.Config.class)
@EnabledIfEnvironmentVariable(named = "NODECODE_API_KEY", matches = ".+")
class NodecodeWithOpenAiChatModelIT {

	private static final String NODECODE_BASE_URL = "https://api.nodecode.ai/v1";

	private static final String DEFAULT_NODECODE_MODEL = "nodecode-cyber-v1";

	@Value("classpath:/prompts/system-message.st")
	private Resource systemResource;

	@Autowired
	private OpenAiChatModel chatModel;

	@Test
	void roleTest() {
		UserMessage userMessage = new UserMessage(
				"Tell me about 3 famous pirates from the Golden Age of Piracy and what they did.");
		SystemPromptTemplate systemPromptTemplate = new SystemPromptTemplate(this.systemResource);
		Message systemMessage = systemPromptTemplate.createMessage(Map.of("name", "Bob", "voice", "pirate"));
		Prompt prompt = new Prompt(List.of(userMessage, systemMessage));
		ChatResponse response = this.chatModel.call(prompt);
		assertThat(response.getResults()).hasSize(1);
		assertThat(response.getResults().get(0).getOutput().getText()).contains("Blackbeard");
		assertThat(response.getResults().get(0).getOutput().getReasoning()).isNotEmpty();
	}

	@Test
	void streamRoleTest() {
		UserMessage userMessage = new UserMessage(
				"Tell me about 3 famous pirates from the Golden Age of Piracy and what they did.");
		SystemPromptTemplate systemPromptTemplate = new SystemPromptTemplate(this.systemResource);
		Message systemMessage = systemPromptTemplate.createMessage(Map.of("name", "Bob", "voice", "pirate"));
		Prompt prompt = new Prompt(List.of(userMessage, systemMessage));
		Flux<ChatResponse> flux = this.chatModel.stream(prompt);

		List<ChatResponse> responses = flux.collectList().block();
		assertThat(responses).isNotNull();
		assertThat(responses.size()).isGreaterThan(1);

		String stitchedResponseContent = responses.stream()
			.map(ChatResponse::getResults)
			.flatMap(List::stream)
			.map(Generation::getOutput)
			.map(AssistantMessage::getText)
			.filter(text -> text != null)
			.collect(Collectors.joining());

		assertThat(stitchedResponseContent).contains("Blackbeard");
	}

	@Test
	void chatClientTest() {
		String content = ChatClient.create(this.chatModel)
			.prompt()
			.user("Name one common Linux port used for SSH.")
			.call()
			.content();
		assertThat(content).contains("22");
	}

	@Test
	void functionCallTest() {
		UserMessage userMessage = new UserMessage("What is the weather in Amsterdam and Tokyo?");

		List<Message> messages = new ArrayList<>(List.of(userMessage));

		var promptOptions = OpenAiChatOptions.builder()
			.model(DEFAULT_NODECODE_MODEL)
			.maxTokens(1024)
			.toolCallbacks(List.of(FunctionToolCallback.builder("getCurrentWeather", new MockWeatherService())
				.description("Get the weather in a location")
				.inputType(MockWeatherService.Request.class)
				.build()))
			.build();

		ToolCallingManager toolCallingManager = DefaultToolCallingManager.builder().build();
		Prompt prompt = new Prompt(messages, promptOptions);
		ChatResponse response = this.chatModel.call(prompt);

		while (response.hasToolCalls()) {
			ToolExecutionResult toolExecutionResult = toolCallingManager.executeToolCalls(prompt, response);
			prompt = new Prompt(toolExecutionResult.conversationHistory(), promptOptions);
			response = this.chatModel.call(prompt);
		}

		assertThat(response.getResult().getOutput().getText()).contains("12", "10");
	}

	static class MockWeatherService implements Function<MockWeatherService.Request, MockWeatherService.Response> {

		@Override
		public Response apply(Request request) {
			double temperature = switch (request.location()) {
				case "Amsterdam", "Amsterdam, Netherlands" -> 12.0;
				case "Tokyo", "Tokyo, Japan" -> 10.0;
				default -> 0.0;
			};
			return new Response(temperature, request.unit() != null ? request.unit() : "C");
		}

		public record Request(String location, String unit) {

		}

		public record Response(double temp, String unit) {

		}

	}

	@SpringBootConfiguration
	static class Config {

		@Bean
		public OpenAiChatModel openAiSdkChatModel() {
			return OpenAiChatModel.builder()
				.options(OpenAiChatOptions.builder()
					.baseUrl(NODECODE_BASE_URL)
					.apiKey(System.getenv("NODECODE_API_KEY"))
					.model(DEFAULT_NODECODE_MODEL)
					.maxTokens(1024)
					.build())
				.build();
		}

	}

}
