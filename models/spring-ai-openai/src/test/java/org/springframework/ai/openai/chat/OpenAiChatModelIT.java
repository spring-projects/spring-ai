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

package org.springframework.ai.openai.chat;

import java.io.IOException;
import java.net.URI;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import com.openai.models.ReasoningEffort;
import org.assertj.core.data.Percentage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import reactor.core.publisher.Flux;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.messages.part.MediaPart;
import org.springframework.ai.chat.messages.part.MessagePart;
import org.springframework.ai.chat.messages.part.StreamingParts;
import org.springframework.ai.chat.messages.part.TextPart;
import org.springframework.ai.chat.messages.part.ToolCallPart;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.metadata.EmptyRateLimit;
import org.springframework.ai.chat.metadata.EmptyUsage;
import org.springframework.ai.chat.metadata.FinishReasonCategory;
import org.springframework.ai.chat.metadata.RateLimit;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.model.MessageAggregator;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.chat.prompt.SystemPromptTemplate;
import org.springframework.ai.content.Media;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.ai.converter.ListOutputConverter;
import org.springframework.ai.converter.MapOutputConverter;
import org.springframework.ai.model.tool.DefaultToolCallingManager;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.model.tool.ToolExecutionResult;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.OpenAiChatOptions.AudioParameters;
import org.springframework.ai.openai.OpenAiChatOptions.AudioParameters.AudioResponseFormat;
import org.springframework.ai.openai.OpenAiChatOptions.AudioParameters.Voice;
import org.springframework.ai.openai.OpenAiChatOptions.StreamOptions;
import org.springframework.ai.openai.OpenAiTestConfiguration;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.convert.support.DefaultConversionService;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.util.MimeTypeUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration tests for {@link OpenAiChatModel}.
 *
 * @author Julien Dubois
 * @author Ilayaperumal Gopinathan
 * @author Dimitar Proynov
 */
@SpringBootTest(classes = OpenAiTestConfiguration.class)
@EnabledIfEnvironmentVariable(named = "OPENAI_API_KEY", matches = ".+")
public class OpenAiChatModelIT {

	// It would be better to use ChatModel.GPT_4O_AUDIO_PREVIEW.asString(); but it can't
	// be used as a constant.
	public static final String DEFAULT_CHAT_MODEL_AUDIO = "gpt-audio";

	@Value("classpath:/prompts/system-message.st")
	private Resource systemResource;

	@Autowired
	private OpenAiChatModel chatModel;

	@Test
	void reasoningContentTest() {
		var promptOptions = OpenAiChatOptions.builder()
			.model("gpt-5.4-mini")
			.reasoningEffort(ReasoningEffort.LOW.toString())
			.build();

		var prompt = new Prompt("What is 2+2? Think step by step.", promptOptions);
		ChatResponse response = this.chatModel.call(prompt);

		assertThat((Object) response.getResult().getOutput().getMetadata().get("reasoningContent")).isNotNull();
		// Official OpenAI Chat Completions does not return the reasoning text, so there
		// is no reasoning part
		assertThat(response.getResult().getOutput().getReasoning()).isEmpty();
	}

	@Test
	void callReturnsASingleTextPart() {
		ChatResponse response = this.chatModel.call(new Prompt("Tell me a joke about cats. Be brief."));

		AssistantMessage message = response.getResult().getOutput();
		assertThat(message.getParts()).hasSize(1);
		assertThat(message.getParts().get(0)).isInstanceOf(TextPart.class);
		assertThat(message.getText()).isNotBlank().isEqualTo(((TextPart) message.getParts().get(0)).text());
	}

	@Test
	void toolCallTurnIsBuiltFromToolCallPartsAndReplayed() {
		ToolCallingManager toolCallingManager = DefaultToolCallingManager.builder().build();
		OpenAiChatOptions options = OpenAiChatOptions.builder()
			.toolCallbacks(List.of(FunctionToolCallback.builder("getCurrentWeather", new MockWeatherService())
				.description("Get the weather in location")
				.inputType(MockWeatherService.Request.class)
				.build()))
			.build();
		Prompt prompt = new Prompt(List
			.of(new UserMessage("What's the weather like in San Francisco, Tokyo, and Paris? Answer in Celsius.")),
				options);

		ChatResponse response = this.chatModel.call(prompt);

		AssistantMessage toolCallTurn = response.getResult().getOutput();
		assertThat(toolCallTurn.hasToolCalls()).isTrue();
		List<ToolCallPart> toolCallParts = toolCallTurn.getParts()
			.stream()
			.filter(ToolCallPart.class::isInstance)
			.map(ToolCallPart.class::cast)
			.toList();
		assertThat(toolCallParts).hasSameSizeAs(toolCallTurn.getToolCalls());
		assertThat(toolCallParts).allSatisfy(part -> {
			assertThat(part.toolCall().id()).isNotBlank();
			assertThat(part.toolCall().name()).isEqualTo("getCurrentWeather");
		});
		assertThat(toolCallTurn.getText()).isNotNull();

		// The history rebuilt from the parts is accepted by the API
		while (response.hasToolCalls()) {
			ToolExecutionResult toolExecutionResult = toolCallingManager.executeToolCalls(prompt, response);
			prompt = new Prompt(toolExecutionResult.conversationHistory(), options);
			response = this.chatModel.call(prompt);
		}
		assertThat(response.getResult().getOutput().getText()).contains("30", "10", "15");
	}

	@Test
	void streamingChunksCarryIndexedPartsThatAggregate() {
		Flux<ChatResponse> flux = this.chatModel.stream(new Prompt("List the days of the week, one per line."));

		AtomicReference<ChatResponse> aggregatedRef = new AtomicReference<>();
		List<ChatResponse> responses = new MessageAggregator().aggregate(flux, aggregatedRef::set)
			.collectList()
			.block();

		// Every chunk carries the completion id, and every part is indexed except the
		// empty text of a chunk without content, which keeps getText() non-null
		assertThat(responses).allSatisfy(chunk -> {
			assertThat(chunk.getMetadata().getId()).isNotBlank();
			if (chunk.getResult() != null) {
				assertThat(chunk.getResult().getOutput().getText()).isNotNull();
				for (MessagePart part : chunk.getResult().getOutput().getParts()) {
					if (!TextPart.of("").equals(part)) {
						assertThat(StreamingParts.partIndex(part)).isNotNull();
						assertThat(StreamingParts.isPartial(part)).isTrue();
					}
				}
			}
		});
		String streamedText = responses.stream()
			.filter(chunk -> chunk.getResult() != null)
			.map(chunk -> chunk.getResult().getOutput().getText())
			.collect(Collectors.joining());

		AssistantMessage aggregated = aggregatedRef.get().getResult().getOutput();
		assertThat(aggregated.getParts()).hasSize(1);
		assertThat(aggregated.getParts().get(0)).isEqualTo(TextPart.of(streamedText));
		assertThat(aggregated.getText()).contains("Monday", "Sunday");
	}

	@Test
	void streamingToolCallTurnAggregatesToCompleteToolCallParts() {
		OpenAiChatOptions options = OpenAiChatOptions.builder()
			.toolCallbacks(List.of(FunctionToolCallback.builder("getCurrentWeather", new MockWeatherService())
				.description("Get the weather in location")
				.inputType(MockWeatherService.Request.class)
				.build()))
			.build();
		Prompt prompt = new Prompt(List.of(new UserMessage("What's the weather like in Paris? Answer in Celsius.")),
				options);

		AtomicReference<ChatResponse> aggregatedRef = new AtomicReference<>();
		List<ChatResponse> responses = new MessageAggregator()
			.aggregate(this.chatModel.stream(prompt), aggregatedRef::set)
			.collectList()
			.block();

		// The argument deltas stream first, as partial parts that are not tool calls,
		// then each tool call streams once, complete
		List<ToolCallPart> streamedToolCallParts = responses.stream()
			.filter(chunk -> chunk.getResult() != null)
			.flatMap(chunk -> chunk.getResult().getOutput().getParts().stream())
			.filter(ToolCallPart.class::isInstance)
			.map(ToolCallPart.class::cast)
			.toList();
		List<ToolCallPart> deltas = streamedToolCallParts.stream().filter(StreamingParts::isPartial).toList();
		List<ToolCallPart> completeCalls = streamedToolCallParts.stream()
			.filter(part -> !StreamingParts.isPartial(part))
			.toList();
		assertThat(deltas).isNotEmpty();
		assertThat(completeCalls).isNotEmpty().allSatisfy(complete -> {
			String joinedDeltas = deltas.stream()
				.filter(delta -> delta.toolCall().id().equals(complete.toolCall().id()))
				.map(delta -> delta.toolCall().arguments())
				.collect(Collectors.joining());
			assertThat(joinedDeltas).isEqualTo(complete.toolCall().arguments());
		});
		assertThat(responses)
			.filteredOn(chunk -> chunk.getResult() != null && chunk.getResult()
				.getOutput()
				.getParts()
				.stream()
				.anyMatch(part -> part instanceof ToolCallPart && StreamingParts.isPartial(part)))
			.isNotEmpty()
			.allSatisfy(chunk -> assertThat(chunk.hasToolCalls()).isFalse());

		AssistantMessage aggregated = aggregatedRef.get().getResult().getOutput();
		assertThat(aggregated.hasToolCalls()).isTrue();
		assertThat(aggregated.getToolCalls()).allSatisfy(toolCall -> {
			assertThat(toolCall.name()).isEqualTo("getCurrentWeather");
			assertThat(toolCall.arguments()).contains("Paris");
		});
		assertThat(aggregated.getParts()).allSatisfy(part -> assertThat(StreamingParts.partIndex(part)).isNull());
	}

	void roleTest() {
		UserMessage userMessage = new UserMessage(
				"Tell me about 3 famous pirates from the Golden Age of Piracy and what they did.");
		SystemPromptTemplate systemPromptTemplate = new SystemPromptTemplate(this.systemResource);
		Message systemMessage = systemPromptTemplate.createMessage(Map.of("name", "Bob", "voice", "pirate"));
		Prompt prompt = new Prompt(List.of(userMessage, systemMessage));
		ChatResponse response = this.chatModel.call(prompt);
		assertThat(response.getResults()).hasSize(1);
		assertThat(response.getResults().get(0).getOutput().getText()).contains("Blackbeard");
		// needs fine tuning... evaluateQuestionAndAnswer(request, response, false);
	}

	@Test
	void testMessageHistory() {
		UserMessage userMessage = new UserMessage(
				"Tell me about 3 famous pirates from the Golden Age of Piracy and why they did.");
		SystemPromptTemplate systemPromptTemplate = new SystemPromptTemplate(this.systemResource);
		Message systemMessage = systemPromptTemplate.createMessage(Map.of("name", "Bob", "voice", "pirate"));
		Prompt prompt = new Prompt(List.of(userMessage, systemMessage));

		ChatResponse response = this.chatModel.call(prompt);
		assertThat(response.getResult().getOutput().getText()).containsAnyOf("Blackbeard", "Bartholomew");

		var promptWithMessageHistory = new Prompt(List.of(new UserMessage("Dummy"), response.getResult().getOutput(),
				new UserMessage("Repeat the last assistant message.")));
		response = this.chatModel.call(promptWithMessageHistory);

		assertThat(response.getResult().getOutput().getText()).containsAnyOf("Blackbeard", "Bartholomew");
	}

	@Test
	void streamCompletenessTest() throws InterruptedException {
		UserMessage userMessage = new UserMessage(
				"List ALL natural numbers in range [1, 100]. Make sure to not omit any. Print the full list here, one after another.");
		Prompt prompt = new Prompt(List.of(userMessage));

		StringBuilder answer = new StringBuilder();
		CountDownLatch latch = new CountDownLatch(1);

		Flux<ChatResponse> chatResponseFlux = this.chatModel.stream(prompt).doOnNext(chatResponse -> {
			if (!chatResponse.getResults().isEmpty()) {
				String responseContent = chatResponse.getResults().get(0).getOutput().getText();
				answer.append(responseContent);
			}
		}).doOnComplete(() -> latch.countDown());
		chatResponseFlux.subscribe();
		assertThat(latch.await(120, TimeUnit.SECONDS)).isTrue();
		IntStream.rangeClosed(1, 100).forEach(n -> assertThat(answer).contains(String.valueOf(n)));
	}

	@Test
	void streamCompletenessTestWithChatResponse() throws InterruptedException {
		UserMessage userMessage = new UserMessage("Who is George Washington? - use first as 1st");
		Prompt prompt = new Prompt(List.of(userMessage));

		StringBuilder answer = new StringBuilder();
		CountDownLatch latch = new CountDownLatch(1);

		ChatClient chatClient = ChatClient.builder(this.chatModel).build();

		Flux<ChatResponse> chatResponseFlux = chatClient.prompt(prompt)
			.stream()
			.chatResponse()
			.doOnNext(chatResponse -> {
				if (!chatResponse.getResults().isEmpty()) {
					String responseContent = chatResponse.getResults().get(0).getOutput().getText();
					answer.append(responseContent);
				}
			})
			.doOnComplete(() -> latch.countDown());
		chatResponseFlux.subscribe();
		assertThat(latch.await(120, TimeUnit.SECONDS)).isTrue();
		assertThat(answer).contains("1st", "George Washington");
	}

	@Test
	void ensureChatResponseAsContentDoesNotSwallowBlankSpace() throws InterruptedException {
		UserMessage userMessage = new UserMessage("Who is George Washington? - use first as 1st");
		Prompt prompt = new Prompt(List.of(userMessage));

		StringBuilder answer = new StringBuilder();
		CountDownLatch latch = new CountDownLatch(1);

		ChatClient chatClient = ChatClient.builder(this.chatModel).build();

		Flux<String> chatResponseFlux = chatClient.prompt(prompt)
			.stream()
			.content()
			.doOnNext(answer::append)
			.doOnComplete(() -> latch.countDown());
		chatResponseFlux.subscribe();
		assertThat(latch.await(120, TimeUnit.SECONDS)).isTrue();
		assertThat(answer).contains("1st", "George Washington");
	}

	@Test
	void intermediateStreamingChunksHaveNullFinishReason() {
		Flux<ChatResponse> flux = this.chatModel.stream(new Prompt("List the days of the week, one per line."));
		List<ChatResponse> withResult = flux.collectList()
			.block()
			.stream()
			// Only consider chunks that carry a generation — some trailing chunks are
			// empty usage-only chunks with no result
			.filter(r -> r.getResult() != null)
			.collect(Collectors.toList());

		assertThat(withResult).hasSizeGreaterThan(1);
		// All intermediate chunks must have a null finish reason
		withResult.subList(0, withResult.size() - 1)
			.forEach(r -> assertThat(r.getResult().getMetadata().getFinishReason()).isNull());
		withResult.subList(0, withResult.size() - 1)
			.forEach(r -> assertThat(r.getResult().getMetadata().getFinishReasonCategory())
				.isEqualTo(FinishReasonCategory.UNSPECIFIED));
		// The final chunk must carry a non-null finish reason (e.g. "STOP")
		assertThat(withResult.get(withResult.size() - 1).getResult().getMetadata().getFinishReason()).isNotNull();
		assertThat(withResult.get(withResult.size() - 1).getResult().getMetadata().getFinishReasonCategory())
			.isEqualTo(FinishReasonCategory.COMPLETED);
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
		assertThat(responses.size()).isGreaterThan(1);

		String stitchedResponseContent = responses.stream()
			.map(ChatResponse::getResults)
			.flatMap(List::stream)
			.map(Generation::getOutput)
			.map(AssistantMessage::getText)
			.collect(Collectors.joining());

		assertThat(stitchedResponseContent).contains("Blackbeard");

	}

	@Test
	void streamingWithTokenUsage() {
		var promptOptions = OpenAiChatOptions.builder()
			.streamOptions(StreamOptions.builder().includeUsage(true).build())
			.reasoningEffort(ReasoningEffort.NONE.toString())
			.seed(1)
			.build();

		var prompt = new Prompt("List two colors of the Polish flag. Be brief.", promptOptions);
		var streamingResponse = this.chatModel.stream(prompt).blockLast();
		var streamingTokenUsage = streamingResponse.getMetadata().getUsage();
		var referenceTokenUsage = this.chatModel.call(prompt).getMetadata().getUsage();

		assertThat(streamingTokenUsage.getPromptTokens()).isGreaterThan(0);
		assertThat(streamingTokenUsage.getCompletionTokens()).isGreaterThan(0);
		assertThat(streamingTokenUsage.getTotalTokens()).isGreaterThan(0);

		assertThat(streamingTokenUsage.getPromptTokens()).isCloseTo(referenceTokenUsage.getPromptTokens(),
				Percentage.withPercentage(25));
		assertThat(streamingTokenUsage.getCompletionTokens()).isCloseTo(referenceTokenUsage.getCompletionTokens(),
				Percentage.withPercentage(25));
		assertThat(streamingTokenUsage.getTotalTokens()).isCloseTo(referenceTokenUsage.getTotalTokens(),
				Percentage.withPercentage(25));

		// Verify metadata fields are preserved during chunk aggregation
		assertThat(streamingResponse.getMetadata().getRateLimit()).isNotNull();
		assertThat(streamingResponse.getMetadata().getPromptMetadata()).isNotNull();
	}

	@Test
	void nonStreamingCallIncludesRateLimitMetadata() {
		ChatResponse response = this.chatModel.call(new Prompt("Reply with OK."));

		RateLimit rateLimit = response.getMetadata().getRateLimit();
		assertThat(rateLimit).isNotInstanceOf(EmptyRateLimit.class);
		assertThat(rateLimit.getRequestsLimit()).isPositive();
		assertThat(rateLimit.getRequestsRemaining()).isNotNull();
		assertThat(rateLimit.getRequestsReset()).isNotNull();
		assertThat(rateLimit.getTokensLimit()).isPositive();
		assertThat(rateLimit.getTokensRemaining()).isNotNull();
		assertThat(rateLimit.getTokensReset()).isNotNull();
	}

	@Test
	void listOutputConverter() {
		DefaultConversionService conversionService = new DefaultConversionService();
		ListOutputConverter outputConverter = new ListOutputConverter(conversionService);

		String format = outputConverter.getFormat();
		String template = """
				List five {subject}
				{format}
				""";
		PromptTemplate promptTemplate = PromptTemplate.builder()
			.template(template)
			.variables(Map.of("subject", "ice cream flavors", "format", format))
			.build();
		Prompt prompt = new Prompt(promptTemplate.createMessage());
		Generation generation = this.chatModel.call(prompt).getResult();

		List<String> list = outputConverter.convert(generation.getOutput().getText());
		assertThat(list).hasSize(5);

	}

	@Test
	void mapOutputConverter() {
		MapOutputConverter outputConverter = new MapOutputConverter();

		String format = outputConverter.getFormat();
		String template = """
				Provide me a List of {subject}
				{format}
				""";
		PromptTemplate promptTemplate = PromptTemplate.builder()
			.template(template)
			.variables(Map.of("subject", "numbers from 1 to 9 under they key name 'numbers'", "format", format))
			.build();
		Prompt prompt = new Prompt(promptTemplate.createMessage());
		Generation generation = this.chatModel.call(prompt).getResult();

		Map<String, Object> result = outputConverter.convert(generation.getOutput().getText());
		assertThat(result.get("numbers")).isEqualTo(Arrays.asList(1, 2, 3, 4, 5, 6, 7, 8, 9));

	}

	@Test
	void beanOutputConverter() {

		BeanOutputConverter<ActorsFilms> outputConverter = new BeanOutputConverter<>(ActorsFilms.class);

		String format = outputConverter.getFormat();
		String template = """
				Generate the filmography for a random actor.
				{format}
				""";
		PromptTemplate promptTemplate = PromptTemplate.builder()
			.template(template)
			.variables(Map.of("format", format))
			.build();
		Prompt prompt = new Prompt(promptTemplate.createMessage());
		Generation generation = this.chatModel.call(prompt).getResult();

		ActorsFilms actorsFilms = outputConverter.convert(generation.getOutput().getText());
	}

	@Test
	void beanOutputConverterRecords() {

		BeanOutputConverter<ActorsFilmsRecord> outputConverter = new BeanOutputConverter<>(ActorsFilmsRecord.class);

		String format = outputConverter.getFormat();
		String template = """
				Generate the filmography of 5 movies for Tom Hanks.
				{format}
				""";
		PromptTemplate promptTemplate = PromptTemplate.builder()
			.template(template)
			.variables(Map.of("format", format))
			.build();
		Prompt prompt = new Prompt(promptTemplate.createMessage());
		Generation generation = this.chatModel.call(prompt).getResult();

		ActorsFilmsRecord actorsFilms = outputConverter.convert(generation.getOutput().getText());
		assertThat(actorsFilms.actor()).isEqualTo("Tom Hanks");
		assertThat(actorsFilms.movies()).hasSize(5);
	}

	@Test
	void beanStreamOutputConverterRecords() {

		BeanOutputConverter<ActorsFilmsRecord> outputConverter = new BeanOutputConverter<>(ActorsFilmsRecord.class);

		String format = outputConverter.getFormat();
		String template = """
				Generate the filmography of 5 movies for Tom Hanks.
				{format}
				""";
		PromptTemplate promptTemplate = PromptTemplate.builder()
			.template(template)
			.variables(Map.of("format", format))
			.build();
		Prompt prompt = new Prompt(promptTemplate.createMessage());

		String generationTextFromStream = this.chatModel.stream(prompt)
			.collectList()
			.block()
			.stream()
			.map(ChatResponse::getResults)
			.flatMap(List::stream)
			.map(Generation::getOutput)
			.map(AssistantMessage::getText)
			.collect(Collectors.joining());

		ActorsFilmsRecord actorsFilms = outputConverter.convert(generationTextFromStream);
		assertThat(actorsFilms.actor()).isEqualTo("Tom Hanks");
		assertThat(actorsFilms.movies()).hasSize(5);
	}

	@Test
	void functionCallTest() {
		ToolCallingManager toolCallingManager = DefaultToolCallingManager.builder().build();

		OpenAiChatOptions options = OpenAiChatOptions.builder()
			.toolCallbacks(List.of(FunctionToolCallback.builder("getCurrentWeather", new MockWeatherService())
				.description("Get the weather in location")
				.inputType(MockWeatherService.Request.class)
				.build()))
			.build();

		Prompt prompt = new Prompt(List
			.of(new UserMessage("What's the weather like in San Francisco, Tokyo, and Paris? Answer in Celsius.")),
				options);

		ChatResponse response = this.chatModel.call(prompt);

		while (response.hasToolCalls()) {
			ToolExecutionResult toolExecutionResult = toolCallingManager.executeToolCalls(prompt, response);
			prompt = new Prompt(toolExecutionResult.conversationHistory(), options);
			response = this.chatModel.call(prompt);
		}

		assertThat(response.getResult().getOutput().getText()).contains("30", "10", "15");
	}

	@Test
	void streamFunctionCallTest() {
		ToolCallingManager toolCallingManager = DefaultToolCallingManager.builder().build();

		OpenAiChatOptions options = OpenAiChatOptions.builder()
			.toolCallbacks(List.of(FunctionToolCallback.builder("getCurrentWeather", new MockWeatherService())
				.description("Get the weather in location")
				.inputType(MockWeatherService.Request.class)
				.build()))
			.build();

		Prompt prompt = new Prompt(
				List.of(new UserMessage("What's the weather like in San Francisco, Tokyo, and Paris in Celsius.")),
				options);

		AtomicReference<ChatResponse> aggregatedRef = new AtomicReference<>();
		new MessageAggregator().aggregate(this.chatModel.stream(prompt), aggregatedRef::set).collectList().block();

		while (aggregatedRef.get().hasToolCalls()) {
			ToolExecutionResult toolExecutionResult = toolCallingManager.executeToolCalls(prompt, aggregatedRef.get());
			prompt = new Prompt(toolExecutionResult.conversationHistory(), options);
			aggregatedRef.set(null);
			new MessageAggregator().aggregate(this.chatModel.stream(prompt), aggregatedRef::set).collectList().block();
		}

		String content = aggregatedRef.get().getResult().getOutput().getText();

		assertThat(content).containsAnyOf("30.0", "30");
		assertThat(content).containsAnyOf("10.0", "10");
		assertThat(content).containsAnyOf("15.0", "15");
	}

	@Test
	void functionCallUsageTest() {
		ToolCallback weatherToolCallback = FunctionToolCallback.builder("getCurrentWeather", new MockWeatherService())
			.description("Get the weather in location")
			.inputType(MockWeatherService.Request.class)
			.build();

		ChatResponse chatResponse = ChatClient.create(this.chatModel)
			.prompt()
			.advisors(ToolCallingAdvisor.builder().build())
			.user("What's the weather like in San Francisco, Tokyo, and Paris? Answer in Celsius.")
			.tools(weatherToolCallback)
			.call()
			.chatResponse();
		Usage usage = chatResponse.getMetadata().getUsage();
		assertThat(usage).isNotNull();
		assertThat(usage).isNotInstanceOf(EmptyUsage.class);
		assertThat(usage).isInstanceOf(DefaultUsage.class);
		assertThat(usage.getPromptTokens()).isPositive();
		assertThat(usage.getCompletionTokens()).isPositive();
		assertThat(usage.getTotalTokens()).isEqualTo(usage.getPromptTokens() + usage.getCompletionTokens());
	}

	@Test
	void streamFunctionCallUsageTest() {
		ToolCallback weatherToolCallback = FunctionToolCallback.builder("getCurrentWeather", new MockWeatherService())
			.description("Get the weather in location")
			.inputType(MockWeatherService.Request.class)
			.build();

		ChatResponse lastResponse = ChatClient.create(this.chatModel)
			.prompt()
			.advisors(ToolCallingAdvisor.builder().build())
			.options(OpenAiChatOptions.builder()
				.streamOptions(StreamOptions.builder().includeUsage(true).build())
				.reasoningEffort(ReasoningEffort.NONE.toString()))
			.user("What's the weather like in San Francisco, Tokyo, and Paris? Answer in Celsius.")
			.tools(weatherToolCallback)
			.stream()
			.chatResponse()
			.last()
			.block();

		Usage usage = lastResponse.getMetadata().getUsage();
		assertThat(usage).isNotNull();
		assertThat(usage).isNotInstanceOf(EmptyUsage.class);
		assertThat(usage).isInstanceOf(DefaultUsage.class);
		assertThat(usage.getPromptTokens()).isPositive();
		assertThat(usage.getCompletionTokens()).isPositive();
		assertThat(usage.getTotalTokens()).isEqualTo(usage.getPromptTokens() + usage.getCompletionTokens());
	}

	@Test
	void multiModalityEmbeddedImage() throws IOException {

		var imageData = new ClassPathResource("/test.png");

		var userMessage = UserMessage.builder()
			.text("Explain what do you see on this picture?")
			.media(List.of(new Media(MimeTypeUtils.IMAGE_PNG, imageData)))
			.build();

		var response = this.chatModel.call(new Prompt(List.of(userMessage), OpenAiChatOptions.builder().build()));
		assertThat(response.getResult().getOutput().getText()).containsAnyOf("bananas", "apple", "bowl", "basket",
				"fruit stand");
	}

	@Test
	void multiModalityImageUrl() throws IOException {

		var userMessage = UserMessage.builder()
			.text("Explain what do you see on this picture?")
			.media(List.of(Media.builder()
				.mimeType(MimeTypeUtils.IMAGE_PNG)
				.data(URI.create("https://docs.spring.io/spring-ai/reference/_images/multimodal.test.png"))
				.build()))
			.build();

		ChatResponse response = this.chatModel
			.call(new Prompt(List.of(userMessage), OpenAiChatOptions.builder().build()));
		assertThat(response.getResult().getOutput().getText()).containsAnyOf("bananas", "apple", "bowl", "basket",
				"fruit stand");
	}

	@Test
	void streamingMultiModalityImageUrl() throws IOException {

		var userMessage = UserMessage.builder()
			.text("Explain what do you see on this picture?")
			.media(List.of(Media.builder()
				.mimeType(MimeTypeUtils.IMAGE_PNG)
				.data(URI.create("https://docs.spring.io/spring-ai/reference/_images/multimodal.test.png"))
				.build()))
			.build();

		Flux<ChatResponse> response = this.chatModel
			.stream(new Prompt(List.of(userMessage), OpenAiChatOptions.builder().build()));

		String content = response.collectList()
			.block()
			.stream()
			.map(ChatResponse::getResults)
			.flatMap(List::stream)
			.map(Generation::getOutput)
			.map(AssistantMessage::getText)
			.collect(Collectors.joining());
		assertThat(content).containsAnyOf("bananas", "apple", "bowl", "basket", "fruit stand");
	}

	@Test
	void multiModalityInterleavedUserParts() {
		var userMessage = UserMessage.builder()
			.part(TextPart.of("Here is a picture:"))
			.part(MediaPart.of(Media.builder()
				.mimeType(MimeTypeUtils.IMAGE_PNG)
				.data(URI.create("https://docs.spring.io/spring-ai/reference/_images/multimodal.test.png"))
				.build()))
			.part(TextPart.of("Explain what do you see on this picture?"))
			.build();

		ChatResponse response = this.chatModel
			.call(new Prompt(List.of(userMessage), OpenAiChatOptions.builder().build()));
		assertThat(response.getResult().getOutput().getText()).containsAnyOf("bananas", "apple", "bowl", "basket",
				"fruit stand");
	}

	@ParameterizedTest(name = "{0} : {displayName} ")
	@ValueSource(strings = { DEFAULT_CHAT_MODEL_AUDIO })
	void multiModalityOutputAudio(String modelName) throws IOException {
		var userMessage = new UserMessage("Tell me joke about Spring Framework");

		ChatResponse response = this.chatModel.call(new Prompt(List.of(userMessage),
				OpenAiChatOptions.builder()
					.model(modelName)
					.outputModalities(List.of("text", "audio"))
					.outputAudio(new AudioParameters(Voice.ALLOY, AudioResponseFormat.WAV))
					.build()));
		assertThat(response.getResult().getOutput().getText()).isNotEmpty();

		byte[] audio = response.getResult().getOutput().getMedia().get(0).getDataAsByteArray();
		assertThat(audio).isNotEmpty();
		// The audio is a media part after the text part holding the transcript
		List<MessagePart> parts = response.getResult().getOutput().getParts();
		assertThat(parts.get(0)).isInstanceOf(TextPart.class);
		assertThat(parts.get(parts.size() - 1)).isInstanceOf(MediaPart.class);
	}

	@ParameterizedTest(name = "{0} : {displayName} ")
	@ValueSource(strings = { DEFAULT_CHAT_MODEL_AUDIO })
	void streamingMultiModalityOutputAudio(String modelName) {
		var userMessage = new UserMessage("Tell me joke about Spring Framework");

		assertThatThrownBy(() -> this.chatModel
			.stream(new Prompt(List.of(userMessage),
					OpenAiChatOptions.builder()
						.model(modelName)
						.outputModalities(List.of("text", "audio"))
						.outputAudio(new AudioParameters(Voice.ALLOY, AudioResponseFormat.WAV))
						.build()))
			.collectList()
			.block()).isInstanceOf(CompletionException.class)
			.hasMessageContaining(
					"audio.format' does not support 'wav' when stream=true. Supported values are: 'pcm16");
	}

	@Test
	void validateCallResponseMetadata() {
		String model = OpenAiChatOptions.DEFAULT_CHAT_MODEL;
		// @formatter:off
		ChatResponse response = ChatClient.create(this.chatModel).prompt()
				.options(OpenAiChatOptions.builder().model(model))
				.user("Tell me about 3 famous pirates from the Golden Age of Piracy and what they did")
				.call()
				.chatResponse();
		// @formatter:on
		assertThat(response.getMetadata().getId()).isNotEmpty();
		assertThat(response.getMetadata().getModel()).containsIgnoringCase(model);
		assertThat(response.getMetadata().getUsage().getPromptTokens()).isPositive();
		assertThat(response.getMetadata().getUsage().getCompletionTokens()).isPositive();
		assertThat(response.getMetadata().getUsage().getTotalTokens()).isPositive();
	}

	@Test
	void validateStoreAndMetadata() {
		OpenAiChatOptions options = OpenAiChatOptions.builder().store(true).metadata(Map.of("type", "dev")).build();

		ChatResponse response = this.chatModel.call(new Prompt("Tell me a joke", options));

		assertThat(response).isNotNull();
	}

	@Test
	void chatMemory() {
		ChatMemory memory = MessageWindowChatMemory.builder().build();
		String conversationId = UUID.randomUUID().toString();

		UserMessage userMessage1 = new UserMessage("My name is James Bond");
		memory.add(conversationId, userMessage1);
		ChatResponse response1 = this.chatModel.call(new Prompt(memory.get(conversationId)));

		assertThat(response1).isNotNull();
		memory.add(conversationId, response1.getResult().getOutput());

		UserMessage userMessage2 = new UserMessage("What is my name?");
		memory.add(conversationId, userMessage2);
		ChatResponse response2 = this.chatModel.call(new Prompt(memory.get(conversationId)));

		assertThat(response2).isNotNull();
		memory.add(conversationId, response2.getResult().getOutput());

		assertThat(response2.getResults()).hasSize(1);
		assertThat(response2.getResult().getOutput().getText()).contains("James Bond");
	}

	@Test
	void chatMemoryWithTools() {
		ToolCallingManager toolCallingManager = DefaultToolCallingManager.builder().build();
		ChatMemory chatMemory = MessageWindowChatMemory.builder().build();
		String conversationId = UUID.randomUUID().toString();

		OpenAiChatOptions chatOptions = OpenAiChatOptions.builder()
			.toolCallbacks(ToolCallbacks.from(new MathTools()))
			.build();
		Prompt prompt = new Prompt(
				List.of(new SystemMessage("You are a helpful assistant."), new UserMessage("What is 6 * 8?")),
				chatOptions);
		chatMemory.add(conversationId, prompt.getInstructions());

		Prompt promptWithMemory = new Prompt(chatMemory.get(conversationId), chatOptions);
		ChatResponse chatResponse = this.chatModel.call(promptWithMemory);
		chatMemory.add(conversationId, chatResponse.getResult().getOutput());

		while (chatResponse.hasToolCalls()) {
			ToolExecutionResult toolExecutionResult = toolCallingManager.executeToolCalls(promptWithMemory,
					chatResponse);
			chatMemory.add(conversationId, toolExecutionResult.conversationHistory()
				.get(toolExecutionResult.conversationHistory().size() - 1));
			promptWithMemory = new Prompt(chatMemory.get(conversationId), chatOptions);
			chatResponse = this.chatModel.call(promptWithMemory);
			chatMemory.add(conversationId, chatResponse.getResult().getOutput());
		}

		assertThat(chatResponse).isNotNull();
		assertThat(chatResponse.getResult().getOutput().getText()).contains("48");

		UserMessage newUserMessage = new UserMessage("What did I ask you earlier?");
		chatMemory.add(conversationId, newUserMessage);

		ChatResponse newResponse = this.chatModel.call(new Prompt(chatMemory.get(conversationId)));

		assertThat(newResponse).isNotNull();
		assertThat(newResponse.getResult().getOutput().getText()).contains("6").contains("8");
	}

	@Test
	void toolChoiceRequiredForcesToolCall() {
		OpenAiChatOptions options = OpenAiChatOptions.builder()
			.model("gpt-5.4-mini")
			.toolChoice("required")
			.toolCallbacks(List.of(FunctionToolCallback.builder("getCurrentWeather", new MockWeatherService())
				.description("Get the weather in location")
				.inputType(MockWeatherService.Request.class)
				.build()))
			.build();

		Prompt prompt = new Prompt(List.of(new UserMessage("What's the weather like in Paris?")), options);
		ChatResponse response = this.chatModel.call(prompt);

		// toolChoice "required" must force the model to call a tool rather than reply
		// in plain text
		assertThat(response.getResult().getOutput().getToolCalls()).isNotEmpty();
	}

	@Test
	void toolChoiceNonePreventsToolCall() {
		OpenAiChatOptions options = OpenAiChatOptions.builder()
			.model("gpt-5.4-mini")
			.toolChoice("none")
			.toolCallbacks(List.of(FunctionToolCallback.builder("getCurrentWeather", new MockWeatherService())
				.description("Get the weather in location")
				.inputType(MockWeatherService.Request.class)
				.build()))
			.build();

		Prompt prompt = new Prompt(List.of(new UserMessage("What's the weather like in Paris?")), options);
		ChatResponse response = this.chatModel.call(prompt);

		// toolChoice "none" must prevent tool calls even when tools are registered
		assertThat(response.getResult().getOutput().getToolCalls()).isEmpty();
		assertThat(response.getResult().getOutput().getText()).isNotBlank();
	}

	@Test
	void testOpenAiRejectsUnknownParameter() {
		OpenAiChatOptions options = OpenAiChatOptions.builder()
			.extraBody(Map.of("extra_body", Map.of("num_ctx", 4096, "num_predict", 10, "top_k", 40)))
			.build();

		Prompt prompt = new Prompt("Test prompt", options);
		assertThatThrownBy(() -> this.chatModel.call(prompt)).hasMessageContaining("extra_body")
			.hasMessageContaining("Unknown parameter");
	}

	@Test
	void toolWithOptionalParameterSucceedsUnderStrictMode() {
		// OpenAiChatOptions#strict(true) requires every schema property to be listed
		// in "required", with optionality expressed via a nullable type instead of
		// omission - see OpenAiChatModel#applyStrictModeRequirements(). GreetingTools
		// has one optional parameter ("title"), which previously made OpenAI reject
		// the tool outright before the model ever got a chance to call it.
		ToolCallingManager toolCallingManager = DefaultToolCallingManager.builder().build();

		OpenAiChatOptions options = OpenAiChatOptions.builder()
			.toolCallbacks(ToolCallbacks.from(new GreetingTools()))
			.strict(true)
			.build();

		Prompt prompt = new Prompt(List.of(new UserMessage("Greet Alice")), options);
		ChatResponse response = this.chatModel.call(prompt);

		while (response.hasToolCalls()) {
			ToolExecutionResult toolExecutionResult = toolCallingManager.executeToolCalls(prompt, response);
			prompt = new Prompt(toolExecutionResult.conversationHistory(), options);
			response = this.chatModel.call(prompt);
		}

		assertThat(response.getResult().getOutput().getText()).contains("Alice");
	}

	record ActorsFilmsRecord(String actor, List<String> movies) {

	}

	static class MathTools {

		@Tool(description = "Multiply the two numbers")
		double multiply(double a, double b) {
			return a * b;
		}

	}

	static class GreetingTools {

		@Tool(description = "Builds a greeting for a person")
		String greet(String name,
				@ToolParam(required = false, description = "Optional title, e.g. Dr., Mr.") String title) {
			return (title != null ? title + " " : "") + name;
		}

	}

}
