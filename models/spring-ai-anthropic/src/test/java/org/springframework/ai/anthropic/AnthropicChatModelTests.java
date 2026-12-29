/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.anthropic;

import java.lang.reflect.Method;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.AnthropicClientAsync;
import com.anthropic.core.JsonValue;
import com.anthropic.core.RequestOptions;
import com.anthropic.core.http.Headers;
import com.anthropic.core.http.HttpResponseFor;
import com.anthropic.core.http.StreamResponse;
import com.anthropic.models.messages.ContentBlock;
import com.anthropic.models.messages.ContentBlockParam;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.MessageDeltaUsage;
import com.anthropic.models.messages.MessageParam;
import com.anthropic.models.messages.Model;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.RawContentBlockDeltaEvent;
import com.anthropic.models.messages.RawContentBlockStartEvent;
import com.anthropic.models.messages.RawContentBlockStopEvent;
import com.anthropic.models.messages.RawMessageDeltaEvent;
import com.anthropic.models.messages.RawMessageStartEvent;
import com.anthropic.models.messages.RawMessageStreamEvent;
import com.anthropic.models.messages.RedactedThinkingBlock;
import com.anthropic.models.messages.StopReason;
import com.anthropic.models.messages.TextBlock;
import com.anthropic.models.messages.ThinkingBlock;
import com.anthropic.models.messages.Tool;
import com.anthropic.models.messages.ToolResultBlockParam;
import com.anthropic.models.messages.ToolUnion;
import com.anthropic.models.messages.ToolUseBlock;
import com.anthropic.models.messages.Usage;
import com.anthropic.services.async.MessageServiceAsync;
import com.anthropic.services.blocking.MessageService;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.reactivestreams.Subscription;
import reactor.core.Disposable;
import reactor.core.publisher.BaseSubscriber;
import reactor.core.publisher.SignalType;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.BooleanNode;

import org.springframework.ai.anthropic.metadata.AnthropicRateLimit;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.RateLimit;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.model.MessageAggregator;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.model.tool.ToolExecutionResult;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.DefaultToolDefinition;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.util.json.schema.JsonSchemaGenerator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * Unit tests for {@link AnthropicChatModel}. Tests request building and response parsing
 * with mocked SDK client.
 *
 * @author Soby Chacko
 * @author Sebastien Deleuze
 * @author Jewoo Shin
 * @author Seeun Kim
 * @author Dimitar Proynov
 * @author Vinay Reddy Kalluri
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AnthropicChatModelTests {

	@Mock
	private AnthropicClient anthropicClient;

	@Mock
	private MessageService messageService;

	@Mock
	private MessageService.WithRawResponse messageServiceWithRawResponse;

	private AnthropicChatModel chatModel;

	@BeforeEach
	@SuppressWarnings("unchecked")
	void setUp() {
		given(this.anthropicClient.messages()).willReturn(this.messageService);
		given(this.messageService.withRawResponse()).willReturn(this.messageServiceWithRawResponse);
		given(this.messageServiceWithRawResponse.create(any(MessageCreateParams.class), any(RequestOptions.class)))
			.willAnswer(invocation -> {
				MessageCreateParams params = invocation.getArgument(0);
				Message message = this.messageService.create(params);
				HttpResponseFor<Message> rawResponse = mock(HttpResponseFor.class);
				given(rawResponse.parse()).willReturn(message);
				given(rawResponse.headers()).willReturn(Headers.builder().build());
				return rawResponse;
			});

		this.chatModel = AnthropicChatModel.builder()
			.anthropicClient(this.anthropicClient)
			.options(AnthropicChatOptions.builder()
				.model(Model.CLAUDE_SONNET_4_6)
				.maxTokens(1024)
				.temperature(0.7)
				.build())
			.build();
	}

	@Test
	void callWithSimpleUserMessage() {
		Message mockResponse = createMockMessage("Hello! How can I help you today?", StopReason.END_TURN);
		given(this.messageService.create(any(MessageCreateParams.class))).willReturn(mockResponse);

		ChatResponse response = this.chatModel.call(new Prompt("Hello"));

		assertThat(response).isNotNull();
		assertThat(response.getResult()).isNotNull();
		assertThat(response.getResult().getOutput().getText()).isEqualTo("Hello! How can I help you today?");

		ArgumentCaptor<MessageCreateParams> captor = ArgumentCaptor.forClass(MessageCreateParams.class);
		verify(this.messageService).create(captor.capture());

		MessageCreateParams request = captor.getValue();
		assertThat(request.model().asString()).isEqualTo("claude-sonnet-4-6");
		assertThat(request.maxTokens()).isEqualTo(1024);
	}

	@Test
	void callWithSystemAndUserMessages() {
		Message mockResponse = createMockMessage("I am a helpful assistant.", StopReason.END_TURN);
		given(this.messageService.create(any(MessageCreateParams.class))).willReturn(mockResponse);

		SystemMessage systemMessage = new SystemMessage("You are a helpful assistant.");
		UserMessage userMessage = new UserMessage("Who are you?");

		ChatResponse response = this.chatModel.call(new Prompt(List.of(systemMessage, userMessage)));

		assertThat(response.getResult().getOutput().getText()).isEqualTo("I am a helpful assistant.");

		ArgumentCaptor<MessageCreateParams> captor = ArgumentCaptor.forClass(MessageCreateParams.class);
		verify(this.messageService).create(captor.capture());

		MessageCreateParams request = captor.getValue();
		assertThat(request.system()).isPresent();
	}

	@Test
	void callWithRuntimeOptionsOverride() {
		Message mockResponse = createMockMessage("Response with override", StopReason.END_TURN);
		given(this.messageService.create(any(MessageCreateParams.class))).willReturn(mockResponse);

		AnthropicChatOptions runtimeOptions = AnthropicChatOptions.builder()
			.model("claude-3-opus-20240229")
			.maxTokens(2048)
			.temperature(0.3)
			.build();

		ChatResponse response = this.chatModel.call(new Prompt("Test", runtimeOptions));

		assertThat(response).isNotNull();

		ArgumentCaptor<MessageCreateParams> captor = ArgumentCaptor.forClass(MessageCreateParams.class);
		verify(this.messageService).create(captor.capture());

		MessageCreateParams request = captor.getValue();
		assertThat(request.model().asString()).isEqualTo("claude-3-opus-20240229");
		assertThat(request.maxTokens()).isEqualTo(2048);
	}

	@Test
	void responseContainsUsageMetadata() {
		Message mockResponse = createMockMessage("Test response", StopReason.END_TURN);
		given(this.messageService.create(any(MessageCreateParams.class))).willReturn(mockResponse);

		ChatResponse response = this.chatModel.call(new Prompt("Test"));

		assertThat(response.getMetadata()).isNotNull();
		assertThat(response.getMetadata().getUsage()).isNotNull();
		assertThat(response.getMetadata().getUsage().getPromptTokens()).isEqualTo(10);
		assertThat(response.getMetadata().getUsage().getCompletionTokens()).isEqualTo(20);
		assertThat(response.getMetadata().getUsage().getTotalTokens()).isEqualTo(30);
	}

	@Test
	void inputUsageIncludesCachedTokens() {
		Message mockResponse = createMockMessage("Test", StopReason.END_TURN);
		given(mockResponse.usage().inputTokens()).willReturn(50L);
		given(mockResponse.usage().cacheReadInputTokens()).willReturn(Optional.of(1000L));
		given(mockResponse.usage().cacheCreationInputTokens()).willReturn(Optional.of(200L));
		given(this.messageService.create(any(MessageCreateParams.class))).willReturn(mockResponse);

		ChatResponse response = this.chatModel.call(new Prompt("Test"));

		var usage = response.getMetadata().getUsage();
		assertThat(usage.getPromptTokens()).isEqualTo(50 + 1000 + 200);
		assertThat(usage.getCompletionTokens()).isEqualTo(20);
		assertThat(usage.getTotalTokens()).isEqualTo(50 + 1000 + 200 + 20);
		assertThat(usage.getCacheReadInputTokens()).isEqualTo(1000L);
		assertThat(usage.getCacheWriteInputTokens()).isEqualTo(200L);
	}

	@Test
	void streamingInputUsageIncludesCachedTokens() {
		givenStream(List.of(messageStartEvent(), textStartEvent(0), textDeltaEvent("Hi", 0), contentBlockStopEvent(0),
				messageDeltaEvent(StopReason.END_TURN, 1000L, 200L)));

		List<ChatResponse> chunks = this.chatModel.stream(new Prompt("Test")).collectList().block();

		var usage = chunks.get(chunks.size() - 1).getMetadata().getUsage();
		assertThat(usage.getPromptTokens()).isEqualTo(10 + 1000 + 200);
		assertThat(usage.getCompletionTokens()).isEqualTo(5);
		assertThat(usage.getTotalTokens()).isEqualTo(10 + 1000 + 200 + 5);
		assertThat(usage.getCacheReadInputTokens()).isEqualTo(1000L);
		assertThat(usage.getCacheWriteInputTokens()).isEqualTo(200L);
	}

	@ParameterizedTest
	@CsvSource(value = { "1000, 200, 1250", "1000, null, 1050", "null, 200, 250", "null, null, 50", "0, 0, 50" },
			nullValues = "null")
	void streamingUsageRetainsCacheTokensFromMessageStart(@Nullable Long cacheRead, @Nullable Long cacheWrite,
			int expectedPromptTokens) {
		givenStream(List.of(messageStartEvent(50L, cacheRead, cacheWrite), messageDeltaEvent(StopReason.END_TURN)));

		ChatResponse response = this.chatModel.stream(new Prompt("Test")).blockLast();

		assertThat(response).isNotNull();
		var usage = response.getMetadata().getUsage();
		assertThat(usage.getPromptTokens()).isEqualTo(expectedPromptTokens);
		assertThat(usage.getCompletionTokens()).isEqualTo(5);
		assertThat(usage.getTotalTokens()).isEqualTo(expectedPromptTokens + 5);
		assertThat(usage.getCacheReadInputTokens()).isEqualTo(cacheRead);
		assertThat(usage.getCacheWriteInputTokens()).isEqualTo(cacheWrite);
	}

	@ParameterizedTest
	@CsvSource(value = { "50, 1000, 200, 1250, 1000, 200", "70, 1500, 300, 1870, 1500, 300",
			"70, null, null, 1270, 1000, 200", "null, 0, null, 250, 0, 200", "null, null, 0, 1050, 1000, 0",
			"0, 0, 0, 0, 0, 0" }, nullValues = "null")
	void streamingUsageReplacesPresentCumulativeCounts(@Nullable Long inputTokens, @Nullable Long cacheRead,
			@Nullable Long cacheWrite, int expectedPromptTokens, long expectedCacheRead, long expectedCacheWrite) {
		givenStream(List.of(messageStartEvent(50L, 1000L, 200L),
				messageDeltaEvent(StopReason.END_TURN, inputTokens, cacheRead, cacheWrite)));

		ChatResponse response = this.chatModel.stream(new Prompt("Test")).blockLast();

		assertThat(response).isNotNull();
		var usage = response.getMetadata().getUsage();
		assertThat(usage.getPromptTokens()).isEqualTo(expectedPromptTokens);
		assertThat(usage.getCompletionTokens()).isEqualTo(5);
		assertThat(usage.getTotalTokens()).isEqualTo(expectedPromptTokens + 5);
		assertThat(usage.getCacheReadInputTokens()).isEqualTo(expectedCacheRead);
		assertThat(usage.getCacheWriteInputTokens()).isEqualTo(expectedCacheWrite);
	}

	@Test
	void streamingUsageRetainsCountsFromPreviousDelta() {
		givenStream(List.of(messageStartEvent(50L, 1000L, 200L), messageDeltaEvent(null, 70L, 1500L, 300L),
				messageDeltaEvent(StopReason.END_TURN)));

		ChatResponse response = this.chatModel.stream(new Prompt("Test")).blockLast();

		assertThat(response).isNotNull();
		var usage = response.getMetadata().getUsage();
		assertThat(usage.getPromptTokens()).isEqualTo(1870);
		assertThat(usage.getCompletionTokens()).isEqualTo(5);
		assertThat(usage.getTotalTokens()).isEqualTo(1875);
		assertThat(usage.getCacheReadInputTokens()).isEqualTo(1500L);
		assertThat(usage.getCacheWriteInputTokens()).isEqualTo(300L);
	}

	@Test
	void responseContainsFinishReason() {
		Message mockResponse = createMockMessage("Stopped at max tokens", StopReason.MAX_TOKENS);
		given(this.messageService.create(any(MessageCreateParams.class))).willReturn(mockResponse);

		ChatResponse response = this.chatModel.call(new Prompt("Test"));

		assertThat(response.getResult().getMetadata().getFinishReason()).isEqualTo("max_tokens");
	}

	@Test
	void responseWithToolUseBlock() {
		Message mockResponse = createMockMessageWithToolUse("toolu_123", "getCurrentWeather",
				JsonValue.from(java.util.Map.of("location", "San Francisco")), StopReason.TOOL_USE);
		given(this.messageService.create(any(MessageCreateParams.class))).willReturn(mockResponse);

		ChatResponse response = this.chatModel
			.call(new Prompt("What's the weather?", AnthropicChatOptions.builder().build()));

		assertThat(response.getResult()).isNotNull();
		AssistantMessage output = response.getResult().getOutput();
		assertThat(output.getToolCalls()).isNotEmpty();
		assertThat(output.getToolCalls()).hasSize(1);

		var toolCall = output.getToolCalls().get(0);
		assertThat(toolCall.id()).isEqualTo("toolu_123");
		assertThat(toolCall.name()).isEqualTo("getCurrentWeather");
		assertThat(toolCall.arguments()).contains("San Francisco");
	}

	@Test
	void thinkingBlockIsReplayedBeforeToolUseBlock() {
		Message toolUseResponse = createMockMessageWithThinkingAndToolUse("thinking text", "thinking-signature",
				"toolu_123", "getCurrentWeather", JsonValue.from(java.util.Map.of("location", "Paris")));
		Message finalResponse = createMockMessage("Done.", StopReason.END_TURN);
		given(this.messageService.create(any(MessageCreateParams.class))).willReturn(toolUseResponse, finalResponse);

		AnthropicChatOptions options = AnthropicChatOptions.builder()
			.toolCallbacks(List.of(new TestToolCallback("getCurrentWeather")))
			.build();
		Prompt prompt = new Prompt("What's the weather?", options);

		ChatResponse response = this.chatModel.call(prompt);
		assertThat(response.getResults()).hasSize(2);
		Generation toolCallGeneration = response.getResult();
		assertThat(toolCallGeneration.getOutput()).isInstanceOf(AnthropicChatModel.AnthropicAssistantMessage.class);
		assertThat(toolCallGeneration.getOutput().getToolCalls()).hasSize(1);
		Generation thinkingGeneration = response.getResults().get(1);
		assertThat(thinkingGeneration.getOutput().getText()).isEqualTo("thinking text");
		assertThat(thinkingGeneration.getOutput().getMetadata()).containsEntry("signature", "thinking-signature");

		ToolExecutionResult toolExecutionResult = ToolCallingManager.builder()
			.build()
			.executeToolCalls(prompt, response);
		this.chatModel.call(new Prompt(toolExecutionResult.conversationHistory(), options));

		ArgumentCaptor<MessageCreateParams> captor = ArgumentCaptor.forClass(MessageCreateParams.class);
		verify(this.messageService, times(2)).create(captor.capture());

		List<ContentBlockParam> replayedAssistantBlocks = assistantBlockParams(captor.getAllValues().get(1));
		assertThat(replayedAssistantBlocks).hasSize(2);
		assertThat(replayedAssistantBlocks.get(0).isThinking()).isTrue();
		assertThat(replayedAssistantBlocks.get(0).asThinking().thinking()).isEqualTo("thinking text");
		assertThat(replayedAssistantBlocks.get(0).asThinking().signature()).isEqualTo("thinking-signature");
		assertThat(replayedAssistantBlocks.get(1).isToolUse()).isTrue();
		assertThat(toolResultBlocks(captor.getAllValues().get(1))).hasSize(1);
	}

	@Test
	void redactedThinkingBlockIsReplayedBeforeToolUseBlock() {
		Message toolUseResponse = createMockMessageWithRedactedThinkingAndToolUse("redacted-data", "toolu_123",
				"getCurrentWeather", JsonValue.from(java.util.Map.of("location", "Paris")));
		Message finalResponse = createMockMessage("Done.", StopReason.END_TURN);
		given(this.messageService.create(any(MessageCreateParams.class))).willReturn(toolUseResponse, finalResponse);

		AnthropicChatOptions options = AnthropicChatOptions.builder()
			.toolCallbacks(List.of(new TestToolCallback("getCurrentWeather")))
			.build();
		Prompt prompt = new Prompt("What's the weather?", options);

		ChatResponse response = this.chatModel.call(prompt);
		assertThat(response.getResults()).hasSize(2);
		Generation toolCallGeneration = response.getResult();
		assertThat(toolCallGeneration.getOutput()).isInstanceOf(AnthropicChatModel.AnthropicAssistantMessage.class);
		assertThat(toolCallGeneration.getOutput().getToolCalls()).hasSize(1);
		Generation redactedGeneration = response.getResults().get(1);
		assertThat(redactedGeneration.getOutput().getMetadata()).containsEntry("data", "redacted-data");

		ToolExecutionResult toolExecutionResult = ToolCallingManager.builder()
			.build()
			.executeToolCalls(prompt, response);
		this.chatModel.call(new Prompt(toolExecutionResult.conversationHistory(), options));

		ArgumentCaptor<MessageCreateParams> captor = ArgumentCaptor.forClass(MessageCreateParams.class);
		verify(this.messageService, times(2)).create(captor.capture());

		List<ContentBlockParam> replayedAssistantBlocks = assistantBlockParams(captor.getAllValues().get(1));
		assertThat(replayedAssistantBlocks).hasSize(2);
		assertThat(replayedAssistantBlocks.get(0).isRedactedThinking()).isTrue();
		assertThat(replayedAssistantBlocks.get(0).asRedactedThinking().data()).isEqualTo("redacted-data");
		assertThat(replayedAssistantBlocks.get(1).isToolUse()).isTrue();
	}

	@Test
	void thinkingBlockIsReplayedBeforeTextAndToolUseBlocks() {
		Message thinkingAndToolUse = createMockMessageWithThinkingAndToolUse("thinking text", "thinking-signature",
				"toolu_123", "getCurrentWeather", JsonValue.from(Map.of("location", "Paris")));
		Message thinkingAndText = createMockMessageWithThinkingAndText("thinking text", "thinking-signature",
				"Let me check the weather.");
		Message toolUseResponse = createMockMessage(List.of(thinkingAndToolUse.content().get(0),
				thinkingAndText.content().get(1), thinkingAndToolUse.content().get(1)), StopReason.TOOL_USE, 15L, 25L);
		Message finalResponse = createMockMessage("Done.", StopReason.END_TURN);
		given(this.messageService.create(any(MessageCreateParams.class))).willReturn(toolUseResponse, finalResponse);

		AnthropicChatOptions options = AnthropicChatOptions.builder()
			.toolCallbacks(List.of(new TestToolCallback("getCurrentWeather")))
			.build();
		Prompt prompt = new Prompt("What's the weather?", options);

		ChatResponse response = this.chatModel.call(prompt);
		ToolExecutionResult toolExecutionResult = ToolCallingManager.builder()
			.build()
			.executeToolCalls(prompt, response);
		this.chatModel.call(new Prompt(toolExecutionResult.conversationHistory(), options));

		ArgumentCaptor<MessageCreateParams> captor = ArgumentCaptor.forClass(MessageCreateParams.class);
		verify(this.messageService, times(2)).create(captor.capture());

		List<ContentBlockParam> replayedAssistantBlocks = assistantBlockParams(captor.getAllValues().get(1));
		assertThat(replayedAssistantBlocks).hasSize(3);
		assertThat(replayedAssistantBlocks.get(0).isThinking()).isTrue();
		assertThat(replayedAssistantBlocks.get(0).asThinking().thinking()).isEqualTo("thinking text");
		assertThat(replayedAssistantBlocks.get(0).asThinking().signature()).isEqualTo("thinking-signature");
		assertThat(replayedAssistantBlocks.get(1).isText()).isTrue();
		assertThat(replayedAssistantBlocks.get(1).asText().text()).isEqualTo("Let me check the weather.");
		assertThat(replayedAssistantBlocks.get(2).isToolUse()).isTrue();
		assertThat(replayedAssistantBlocks.get(2).asToolUse().id()).isEqualTo("toolu_123");
	}

	@ParameterizedTest
	@ValueSource(strings = { "thinking text", "" })
	void thinkingBlocksAreReplayedAfterMetadataJsonRoundTrip(String thinking) {
		String signature = "signature+/=\nopaque";
		String redactedData = "redacted+/=\nopaque";
		Message thinkingResponse = createMockMessageWithThinkingAndToolUse(thinking, signature, "toolu_123",
				"getCurrentWeather", JsonValue.from(Map.of("location", "Paris")));
		Message redactedResponse = createMockMessageWithRedactedThinkingAndToolUse(redactedData, "toolu_123",
				"getCurrentWeather", JsonValue.from(Map.of("location", "Paris")));
		Message response = createMockMessage(List.of(thinkingResponse.content().get(0),
				redactedResponse.content().get(0), thinkingResponse.content().get(1)), StopReason.TOOL_USE, 15L, 25L);
		given(this.messageService.create(any(MessageCreateParams.class))).willReturn(response);

		AssistantMessage output = this.chatModel.call(new Prompt("What's the weather?")).getResult().getOutput();
		AssistantMessage restored = restoreAssistantMetadata(output);
		List<ContentBlockParam> blocks = replayedAssistantBlocks(restored);

		assertThat(blocks).hasSize(3);
		assertThat(blocks.get(0).asThinking().thinking()).isEqualTo(thinking);
		assertThat(blocks.get(0).asThinking().signature()).isEqualTo(signature);
		assertThat(blocks.get(1).asRedactedThinking().data()).isEqualTo(redactedData);
		assertThat(blocks.get(2).asToolUse().id()).isEqualTo("toolu_123");
		assertThat(blocks.get(2).asToolUse().name()).isEqualTo("getCurrentWeather");
	}

	@Test
	void mixedTypedAndMapThinkingBlocksKeepTheirOrder() {
		AssistantMessage message = assistantWithThinkingContents(List.of(
				AnthropicChatModel.AnthropicThinkingContent.thinking("first", "first-signature"),
				Map.of("redactedData", "redacted-data"), Map.of("thinking", "", "signature", "last-signature")));

		List<ContentBlockParam> blocks = replayedAssistantBlocks(message);

		assertThat(blocks).hasSize(4);
		assertThat(blocks.get(0).asThinking().signature()).isEqualTo("first-signature");
		assertThat(blocks.get(1).asRedactedThinking().data()).isEqualTo("redacted-data");
		assertThat(blocks.get(2).asThinking().thinking()).isEmpty();
		assertThat(blocks.get(2).asThinking().signature()).isEqualTo("last-signature");
		assertThat(blocks.get(3).isToolUse()).isTrue();
	}

	@ParameterizedTest
	@MethodSource("invalidThinkingContents")
	void invalidThinkingMetadataDoesNotReplayPartialBlocks(Object invalidContent) {
		AssistantMessage message = assistantWithThinkingContents(List
			.of(AnthropicChatModel.AnthropicThinkingContent.thinking("valid", "valid-signature"), invalidContent));

		List<ContentBlockParam> blocks = replayedAssistantBlocks(message);

		assertThat(blocks).singleElement().satisfies(block -> assertThat(block.isToolUse()).isTrue());
	}

	private static Stream<Object> invalidThinkingContents() {
		return Stream.of(Map.of(), Map.of("thinking", "missing signature"), Map.of("signature", "missing thinking"),
				Map.of("thinking", 42, "signature", "signature"), Map.of("thinking", "text", "signature", 42),
				Map.of("redactedData", 42),
				Map.of("thinking", "text", "signature", "signature", "redactedData", "ambiguous"), "not a block");
	}

	private static AssistantMessage assistantWithThinkingContents(List<?> contents) {
		return AssistantMessage.builder()
			.content("")
			.toolCalls(List.of(new AssistantMessage.ToolCall("toolu_123", "function", "getCurrentWeather", "{}")))
			.properties(Map.of(AnthropicChatModel.ANTHROPIC_THINKING_CONTENTS_PROPERTY, contents))
			.build();
	}

	private static AssistantMessage restoreAssistantMetadata(AssistantMessage message) {
		JsonMapper mapper = JsonMapper.builder().build();
		Map<String, Object> metadata = mapper.readValue(mapper.writeValueAsString(message.getMetadata()),
				new TypeReference<Map<String, Object>>() {
				});
		return AssistantMessage.builder()
			.content(message.getText())
			.toolCalls(message.getToolCalls())
			.properties(metadata)
			.build();
	}

	private List<ContentBlockParam> replayedAssistantBlocks(AssistantMessage message) {
		ToolResponseMessage toolResponse = ToolResponseMessage.builder()
			.responses(List.of(new ToolResponseMessage.ToolResponse("toolu_123", "getCurrentWeather", "sunny")))
			.build();
		Prompt prompt = new Prompt(List.of(new UserMessage("What's the weather?"), message, toolResponse),
				this.chatModel.getOptions());
		return assistantBlockParams(this.chatModel.createRequest(prompt, false));
	}

	@Test
	void thinkingResponseReturnsFinalAssistantGenerationAsPrimary() {
		Message mockResponse = createMockMessageWithThinkingAndText("thinking text", "thinking-signature",
				"Final answer.");
		given(this.messageService.create(any(MessageCreateParams.class))).willReturn(mockResponse);

		ChatResponse response = this.chatModel.call(new Prompt("Explain it"));

		assertThat(response.getResults()).hasSize(2);
		Generation finalGeneration = response.getResult();
		assertThat(finalGeneration.getOutput().getText()).isEqualTo("Final answer.");
		assertThat(finalGeneration.getOutput()).isInstanceOf(AnthropicChatModel.AnthropicAssistantMessage.class);
		AnthropicChatModel.AnthropicAssistantMessage output = (AnthropicChatModel.AnthropicAssistantMessage) finalGeneration
			.getOutput();
		assertThat(output.hasThinkingContents()).isTrue();

		Generation thinkingGeneration = response.getResults().get(1);
		assertThat(thinkingGeneration.getOutput().getText()).isEqualTo("thinking text");
		assertThat(thinkingGeneration.getOutput().getMetadata()).containsEntry("signature", "thinking-signature");
	}

	@ParameterizedTest
	@ValueSource(booleans = { false, true })
	@SuppressWarnings("unchecked")
	void streamingThinkingBlockIsReplayedBeforeToolUseBlock(boolean restoreFromJson) {
		List<RawMessageStreamEvent> events = List.of(messageStartEvent(), thinkingStartEvent(),
				thinkingDeltaEvent("thinking "), thinkingDeltaEvent("text"), signatureDeltaEvent("thinking-signature"),
				contentBlockStopEvent(0), toolUseStartEvent("toolu_123", "getCurrentWeather"),
				inputJsonDeltaEvent("{\"location\":\"Paris\"}"), contentBlockStopEvent(1),
				messageDeltaEvent(StopReason.TOOL_USE));
		StreamResponse<RawMessageStreamEvent> streamResponse = mock(StreamResponse.class);
		given(streamResponse.stream()).willReturn(events.stream());

		HttpResponseFor<StreamResponse<RawMessageStreamEvent>> rawResponse = mock(HttpResponseFor.class);
		given(rawResponse.parse()).willReturn(streamResponse);
		given(rawResponse.headers()).willReturn(Headers.builder().build());

		given(this.messageServiceWithRawResponse.createStreaming(any(MessageCreateParams.class),
				any(RequestOptions.class)))
			.willReturn(rawResponse);
		Message finalResponse = createMockMessage("Done.", StopReason.END_TURN);
		given(this.messageService.create(any(MessageCreateParams.class))).willReturn(finalResponse);

		AnthropicChatOptions options = AnthropicChatOptions.builder()
			.toolCallbacks(List.of(new TestToolCallback("getCurrentWeather")))
			.build();
		Prompt prompt = new Prompt("What's the weather?", options);
		AtomicReference<ChatResponse> aggregatedResponse = new AtomicReference<>();

		new MessageAggregator().aggregate(this.chatModel.stream(prompt), aggregatedResponse::set).collectList().block();
		ToolExecutionResult toolExecutionResult = ToolCallingManager.builder()
			.build()
			.executeToolCalls(prompt, aggregatedResponse.get());
		this.chatModel.call(new Prompt(toolExecutionResult.conversationHistory()
			.stream()
			.map(message -> restoreFromJson && message instanceof AssistantMessage assistant
					? restoreAssistantMetadata(assistant) : message)
			.toList(), options));

		ArgumentCaptor<MessageCreateParams> captor = ArgumentCaptor.forClass(MessageCreateParams.class);
		verify(this.messageService).create(captor.capture());

		List<ContentBlockParam> replayedAssistantBlocks = assistantBlockParams(captor.getValue());
		assertThat(replayedAssistantBlocks).hasSize(2);
		assertThat(replayedAssistantBlocks.get(0).isThinking()).isTrue();
		assertThat(replayedAssistantBlocks.get(0).asThinking().thinking()).isEqualTo("thinking text");
		assertThat(replayedAssistantBlocks.get(0).asThinking().signature()).isEqualTo("thinking-signature");
		assertThat(replayedAssistantBlocks.get(1).isToolUse()).isTrue();
	}

	@Test
	@SuppressWarnings("unchecked")
	void streamingThinkingBlockIsReplayedBeforeTextAndToolUseBlocks() {
		List<RawMessageStreamEvent> events = List.of(messageStartEvent(), thinkingStartEvent(),
				thinkingDeltaEvent("thinking "), thinkingDeltaEvent("text"), signatureDeltaEvent("thinking-signature"),
				contentBlockStopEvent(0), textStartEvent(1), textDeltaEvent("Let me check the weather.", 1),
				contentBlockStopEvent(1), toolUseStartEvent("toolu_123", "getCurrentWeather", 2),
				inputJsonDeltaEvent("{\"location\":\"Paris\"}", 2), contentBlockStopEvent(2),
				messageDeltaEvent(StopReason.TOOL_USE));
		StreamResponse<RawMessageStreamEvent> streamResponse = mock(StreamResponse.class);
		given(streamResponse.stream()).willReturn(events.stream());

		HttpResponseFor<StreamResponse<RawMessageStreamEvent>> rawResponse = mock(HttpResponseFor.class);
		given(rawResponse.parse()).willReturn(streamResponse);
		given(rawResponse.headers()).willReturn(Headers.builder().build());

		given(this.messageServiceWithRawResponse.createStreaming(any(MessageCreateParams.class),
				any(RequestOptions.class)))
			.willReturn(rawResponse);
		Message finalResponse = createMockMessage("Done.", StopReason.END_TURN);
		given(this.messageService.create(any(MessageCreateParams.class))).willReturn(finalResponse);

		AnthropicChatOptions options = AnthropicChatOptions.builder()
			.toolCallbacks(List.of(new TestToolCallback("getCurrentWeather")))
			.build();
		Prompt prompt = new Prompt("What's the weather?", options);
		AtomicReference<ChatResponse> aggregatedResponse = new AtomicReference<>();

		new MessageAggregator().aggregate(this.chatModel.stream(prompt), aggregatedResponse::set).collectList().block();
		ToolExecutionResult toolExecutionResult = ToolCallingManager.builder()
			.build()
			.executeToolCalls(prompt, aggregatedResponse.get());
		this.chatModel.call(new Prompt(toolExecutionResult.conversationHistory(), options));

		ArgumentCaptor<MessageCreateParams> captor = ArgumentCaptor.forClass(MessageCreateParams.class);
		verify(this.messageService).create(captor.capture());

		List<ContentBlockParam> replayedAssistantBlocks = assistantBlockParams(captor.getValue());
		assertThat(replayedAssistantBlocks).hasSize(3);
		assertThat(replayedAssistantBlocks.get(0).isThinking()).isTrue();
		assertThat(replayedAssistantBlocks.get(0).asThinking().thinking()).isEqualTo("thinking text");
		assertThat(replayedAssistantBlocks.get(0).asThinking().signature()).isEqualTo("thinking-signature");
		assertThat(replayedAssistantBlocks.get(1).isText()).isTrue();
		assertThat(replayedAssistantBlocks.get(1).asText().text()).isEqualTo("Let me check the weather.");
		assertThat(replayedAssistantBlocks.get(2).isToolUse()).isTrue();
		assertThat(replayedAssistantBlocks.get(2).asToolUse().id()).isEqualTo("toolu_123");
	}

	@Test
	@SuppressWarnings("unchecked")
	void streamingThinkingDeltasExposeThinkingTextInMetadata() {
		List<RawMessageStreamEvent> events = List.of(messageStartEvent(), thinkingStartEvent(),
				thinkingDeltaEvent("thinking "), thinkingDeltaEvent("text"), signatureDeltaEvent("thinking-signature"),
				contentBlockStopEvent(0), messageDeltaEvent(StopReason.END_TURN));
		StreamResponse<RawMessageStreamEvent> streamResponse = mock(StreamResponse.class);
		given(streamResponse.stream()).willReturn(events.stream());

		HttpResponseFor<StreamResponse<RawMessageStreamEvent>> rawResponse = mock(HttpResponseFor.class);
		given(rawResponse.parse()).willReturn(streamResponse);
		given(rawResponse.headers()).willReturn(Headers.builder().build());

		given(this.messageServiceWithRawResponse.createStreaming(any(MessageCreateParams.class),
				any(RequestOptions.class)))
			.willReturn(rawResponse);

		List<ChatResponse> responses = this.chatModel.stream(new Prompt("Think about it.")).collectList().block();

		assertThat(responses).isNotNull();
		List<AssistantMessage> thinkingDeltas = responses.stream()
			.map(response -> response.getResult().getOutput())
			.filter(message -> message.getMetadata().containsKey(AnthropicChatModel.THINKING_METADATA_KEY))
			.toList();
		assertThat(thinkingDeltas)
			.extracting(message -> message.getMetadata().get(AnthropicChatModel.THINKING_TEXT_METADATA_KEY))
			.containsExactly("thinking ", "text");
		assertThat(thinkingDeltas).allSatisfy(message -> assertThat(message.getText()).isNull());
	}

	@Test
	void cacheOptionsIsMergedFromRuntimePrompt() {
		AnthropicChatModel model = AnthropicChatModel.builder()
			.anthropicClient(this.anthropicClient)
			.options(AnthropicChatOptions.builder().model("default-model").maxTokens(1000).build())
			.build();

		AnthropicCacheOptions cacheOptions = AnthropicCacheOptions.builder()
			.strategy(AnthropicCacheStrategy.SYSTEM_ONLY)
			.build();

		AnthropicChatOptions runtimeOptions = AnthropicChatOptions.builder().cacheOptions(cacheOptions).build();

		Prompt requestPrompt = new Prompt("Test", runtimeOptions);

		AnthropicChatOptions mergedOptions = (AnthropicChatOptions) requestPrompt.getOptions();
		assertThat(mergedOptions.getCacheOptions()).isNotNull();
		assertThat(mergedOptions.getCacheOptions().getStrategy()).isEqualTo(AnthropicCacheStrategy.SYSTEM_ONLY);
	}

	@Test
	void cacheToolResultsPlacesBreakpointOnLastToolResultBlock() {
		Message mockResponse = createMockMessage("Done.", StopReason.END_TURN);
		given(this.messageService.create(any(MessageCreateParams.class))).willReturn(mockResponse);

		AnthropicCacheOptions cacheOptions = AnthropicCacheOptions.builder()
			.strategy(AnthropicCacheStrategy.CONVERSATION_HISTORY)
			.cacheToolResults(true)
			.build();
		AnthropicChatOptions options = AnthropicChatOptions.builder().cacheOptions(cacheOptions).build();

		this.chatModel.call(new Prompt(toolCallingConversation(), options));

		ArgumentCaptor<MessageCreateParams> captor = ArgumentCaptor.forClass(MessageCreateParams.class);
		verify(this.messageService).create(captor.capture());

		assertThat(lastToolResultBlock(captor.getValue()).cacheControl()).isPresent();
	}

	@Test
	void cacheToolResultsDisabledByDefaultLeavesToolResultsUncached() {
		Message mockResponse = createMockMessage("Done.", StopReason.END_TURN);
		given(this.messageService.create(any(MessageCreateParams.class))).willReturn(mockResponse);

		// CONVERSATION_HISTORY alone (without cacheToolResults) must not place a
		// breakpoint on tool result blocks.
		AnthropicCacheOptions cacheOptions = AnthropicCacheOptions.builder()
			.strategy(AnthropicCacheStrategy.CONVERSATION_HISTORY)
			.build();
		AnthropicChatOptions options = AnthropicChatOptions.builder().cacheOptions(cacheOptions).build();

		this.chatModel.call(new Prompt(toolCallingConversation(), options));

		ArgumentCaptor<MessageCreateParams> captor = ArgumentCaptor.forClass(MessageCreateParams.class);
		verify(this.messageService).create(captor.capture());

		assertThat(lastToolResultBlock(captor.getValue()).cacheControl()).isEmpty();
	}

	@Test
	void cacheToolResultsOnlyBreaksTheLastToolResultMessage() {
		Message mockResponse = createMockMessage("Done.", StopReason.END_TURN);
		given(this.messageService.create(any(MessageCreateParams.class))).willReturn(mockResponse);

		AnthropicCacheOptions cacheOptions = AnthropicCacheOptions.builder()
			.strategy(AnthropicCacheStrategy.CONVERSATION_HISTORY)
			.cacheToolResults(true)
			.build();
		AnthropicChatOptions options = AnthropicChatOptions.builder().cacheOptions(cacheOptions).build();

		// Two tool-calling rounds: only the final tool result should carry a breakpoint.
		List<org.springframework.ai.chat.messages.Message> messages = List.of(
				new UserMessage("What's the weather in Paris and Berlin?"), assistantToolCall("toolu_1", "Paris"),
				toolResult("toolu_1", "Sunny and 25C in Paris."), assistantToolCall("toolu_2", "Berlin"),
				toolResult("toolu_2", "Cloudy and 12C in Berlin."));

		this.chatModel.call(new Prompt(messages, options));

		ArgumentCaptor<MessageCreateParams> captor = ArgumentCaptor.forClass(MessageCreateParams.class);
		verify(this.messageService).create(captor.capture());

		List<ToolResultBlockParam> toolResults = toolResultBlocks(captor.getValue());
		assertThat(toolResults).hasSize(2);
		assertThat(toolResults.get(0).cacheControl()).isEmpty();
		assertThat(toolResults.get(1).cacheControl()).isPresent();
	}

	@Test
	void multiTurnConversation() {
		Message mockResponse = createMockMessage("Paris is the capital of France.", StopReason.END_TURN);
		given(this.messageService.create(any(MessageCreateParams.class))).willReturn(mockResponse);

		UserMessage user1 = new UserMessage("What is the capital of France?");
		AssistantMessage assistant1 = new AssistantMessage("The capital of France is Paris.");
		UserMessage user2 = new UserMessage("What is its population?");

		ChatResponse response = this.chatModel.call(new Prompt(List.of(user1, assistant1, user2)));

		assertThat(response.getResult().getOutput().getText()).isEqualTo("Paris is the capital of France.");

		ArgumentCaptor<MessageCreateParams> captor = ArgumentCaptor.forClass(MessageCreateParams.class);
		verify(this.messageService).create(captor.capture());

		MessageCreateParams request = captor.getValue();
		assertThat(request.messages()).hasSize(3);
	}

	@Test
	void callWithOutputConfig() {
		Message mockResponse = createMockMessage("{ \"name\": \"test\" }", StopReason.END_TURN);
		given(this.messageService.create(any(MessageCreateParams.class))).willReturn(mockResponse);

		OutputConfig outputConfig = OutputConfig.builder().effort(OutputConfig.Effort.HIGH).build();

		AnthropicChatOptions options = AnthropicChatOptions.builder().outputConfig(outputConfig).build();

		ChatResponse response = this.chatModel.call(new Prompt("Generate JSON", options));

		assertThat(response).isNotNull();

		ArgumentCaptor<MessageCreateParams> captor = ArgumentCaptor.forClass(MessageCreateParams.class);
		verify(this.messageService).create(captor.capture());

		MessageCreateParams request = captor.getValue();
		assertThat(request.outputConfig()).isPresent();
		assertThat(request.outputConfig().get().effort()).isPresent();
		assertThat(request.outputConfig().get().effort().get()).isEqualTo(OutputConfig.Effort.HIGH);
	}

	@Test
	void callWithOutputSchema() {
		Message mockResponse = createMockMessage("{ \"name\": \"France\" }", StopReason.END_TURN);
		given(this.messageService.create(any(MessageCreateParams.class))).willReturn(mockResponse);

		AnthropicChatOptions options = AnthropicChatOptions.builder()
			.outputSchema("{\"type\":\"object\",\"properties\":{\"name\":{\"type\":\"string\"}}}")
			.build();

		ChatResponse response = this.chatModel.call(new Prompt("Generate JSON", options));

		assertThat(response).isNotNull();

		ArgumentCaptor<MessageCreateParams> captor = ArgumentCaptor.forClass(MessageCreateParams.class);
		verify(this.messageService).create(captor.capture());

		MessageCreateParams request = captor.getValue();
		assertThat(request.outputConfig()).isPresent();
		assertThat(request.outputConfig().get().format()).isPresent();
	}

	@Test
	void callWithHttpHeaders() {
		Message mockResponse = createMockMessage("Hello", StopReason.END_TURN);
		given(this.messageService.create(any(MessageCreateParams.class))).willReturn(mockResponse);

		AnthropicChatOptions options = AnthropicChatOptions.builder()
			.httpHeaders(Map.of("X-Custom-Header", "custom-value", "X-Request-Id", "req-123"))
			.build();

		ChatResponse response = this.chatModel.call(new Prompt("Hello", options));

		assertThat(response).isNotNull();

		ArgumentCaptor<MessageCreateParams> captor = ArgumentCaptor.forClass(MessageCreateParams.class);
		verify(this.messageService).create(captor.capture());

		MessageCreateParams request = captor.getValue();
		assertThat(request._additionalHeaders().values("X-Custom-Header")).contains("custom-value");
		assertThat(request._additionalHeaders().values("X-Request-Id")).contains("req-123");
	}

	@Test
	void callWithSkillContainerWiresAdditionalBodyAndBetaHeaders() {
		Message mockResponse = createMockMessage("Created spreadsheet", StopReason.END_TURN);
		given(this.messageService.create(any(MessageCreateParams.class))).willReturn(mockResponse);

		AnthropicChatOptions options = AnthropicChatOptions.builder().skill(AnthropicSkill.XLSX).build();

		ChatResponse response = this.chatModel.call(new Prompt("Create an Excel file", options));

		assertThat(response).isNotNull();

		ArgumentCaptor<MessageCreateParams> captor = ArgumentCaptor.forClass(MessageCreateParams.class);
		verify(this.messageService).create(captor.capture());

		MessageCreateParams request = captor.getValue();
		// Verify beta headers are set for skills
		assertThat(request._additionalHeaders().values("anthropic-beta")).isNotEmpty();
		String betaHeader = String.join(",", request._additionalHeaders().values("anthropic-beta"));
		assertThat(betaHeader).contains("skills-2025-10-02");
		assertThat(betaHeader).contains("code-execution-2025-08-25");
		assertThat(betaHeader).contains("files-api-2025-04-14");
		// Verify container body property is set
		assertThat(request._additionalBodyProperties()).containsKey("container");
	}

	private static List<org.springframework.ai.chat.messages.Message> toolCallingConversation() {
		return List.of(new UserMessage("What's the weather in Paris?"), assistantToolCall("toolu_1", "Paris"),
				toolResult("toolu_1", "Sunny and 25C in Paris."));
	}

	private static AssistantMessage assistantToolCall(String id, String city) {
		return AssistantMessage.builder()
			.content("")
			.toolCalls(
					List.of(new AssistantMessage.ToolCall(id, "function", "getWeather", "{\"city\":\"" + city + "\"}")))
			.build();
	}

	private static ToolResponseMessage toolResult(String id, String data) {
		return ToolResponseMessage.builder()
			.responses(List.of(new ToolResponseMessage.ToolResponse(id, "getWeather", data)))
			.build();
	}

	private static List<ContentBlockParam> assistantBlockParams(MessageCreateParams request) {
		for (MessageParam message : request.messages()) {
			if (message.role() == MessageParam.Role.ASSISTANT && message.content().isBlockParams()) {
				return message.content().asBlockParams();
			}
		}
		return List.of();
	}

	private static List<ToolResultBlockParam> toolResultBlocks(MessageCreateParams request) {
		List<ToolResultBlockParam> blocks = new java.util.ArrayList<>();
		for (MessageParam message : request.messages()) {
			if (message.content().isBlockParams()) {
				for (ContentBlockParam block : message.content().asBlockParams()) {
					if (block.isToolResult()) {
						blocks.add(block.asToolResult());
					}
				}
			}
		}
		return blocks;
	}

	private static ToolResultBlockParam lastToolResultBlock(MessageCreateParams request) {
		List<ToolResultBlockParam> blocks = toolResultBlocks(request);
		assertThat(blocks).isNotEmpty();
		return blocks.get(blocks.size() - 1);
	}

	private Message createMockMessageWithThinkingAndText(String thinking, String signature, String text) {
		ThinkingBlock thinkingBlock = mock(ThinkingBlock.class);
		given(thinkingBlock.thinking()).willReturn(thinking);
		given(thinkingBlock.signature()).willReturn(signature);

		ContentBlock thinkingContentBlock = mock(ContentBlock.class);
		given(thinkingContentBlock.isText()).willReturn(false);
		given(thinkingContentBlock.isToolUse()).willReturn(false);
		given(thinkingContentBlock.isThinking()).willReturn(true);
		given(thinkingContentBlock.asThinking()).willReturn(thinkingBlock);

		TextBlock textBlock = mock(TextBlock.class);
		given(textBlock.text()).willReturn(text);

		ContentBlock textContentBlock = mock(ContentBlock.class);
		given(textContentBlock.isText()).willReturn(true);
		given(textContentBlock.asText()).willReturn(textBlock);

		return createMockMessage(List.of(thinkingContentBlock, textContentBlock), StopReason.END_TURN, 10L, 20L);
	}

	private Message createMockMessageWithThinkingAndToolUse(String thinking, String signature, String toolId,
			String toolName, JsonValue input) {
		ThinkingBlock thinkingBlock = mock(ThinkingBlock.class);
		given(thinkingBlock.thinking()).willReturn(thinking);
		given(thinkingBlock.signature()).willReturn(signature);

		ContentBlock thinkingContentBlock = mock(ContentBlock.class);
		given(thinkingContentBlock.isText()).willReturn(false);
		given(thinkingContentBlock.isToolUse()).willReturn(false);
		given(thinkingContentBlock.isThinking()).willReturn(true);
		given(thinkingContentBlock.asThinking()).willReturn(thinkingBlock);

		ContentBlock toolUseContentBlock = toolUseContentBlock(toolId, toolName, input);

		return createMockMessage(List.of(thinkingContentBlock, toolUseContentBlock), StopReason.TOOL_USE, 15L, 25L);
	}

	private Message createMockMessageWithRedactedThinkingAndToolUse(String data, String toolId, String toolName,
			JsonValue input) {
		RedactedThinkingBlock redactedThinkingBlock = mock(RedactedThinkingBlock.class);
		given(redactedThinkingBlock.data()).willReturn(data);

		ContentBlock redactedThinkingContentBlock = mock(ContentBlock.class);
		given(redactedThinkingContentBlock.isText()).willReturn(false);
		given(redactedThinkingContentBlock.isToolUse()).willReturn(false);
		given(redactedThinkingContentBlock.isThinking()).willReturn(false);
		given(redactedThinkingContentBlock.isRedactedThinking()).willReturn(true);
		given(redactedThinkingContentBlock.asRedactedThinking()).willReturn(redactedThinkingBlock);

		ContentBlock toolUseContentBlock = toolUseContentBlock(toolId, toolName, input);

		return createMockMessage(List.of(redactedThinkingContentBlock, toolUseContentBlock), StopReason.TOOL_USE, 15L,
				25L);
	}

	private ContentBlock toolUseContentBlock(String toolId, String toolName, JsonValue input) {
		ToolUseBlock toolUseBlock = mock(ToolUseBlock.class);
		given(toolUseBlock.id()).willReturn(toolId);
		given(toolUseBlock.name()).willReturn(toolName);
		given(toolUseBlock._input()).willReturn(input);

		ContentBlock contentBlock = mock(ContentBlock.class);
		given(contentBlock.isText()).willReturn(false);
		given(contentBlock.isToolUse()).willReturn(true);
		given(contentBlock.asToolUse()).willReturn(toolUseBlock);
		return contentBlock;
	}

	private Message createMockMessage(List<ContentBlock> contentBlocks, StopReason stopReason, long inputTokens,
			long outputTokens) {
		Usage usage = mock(Usage.class);
		given(usage.inputTokens()).willReturn(inputTokens);
		given(usage.outputTokens()).willReturn(outputTokens);

		Message message = mock(Message.class);
		given(message.id()).willReturn("msg_123");
		given(message.model()).willReturn(Model.CLAUDE_SONNET_4_6);
		given(message.content()).willReturn(contentBlocks);
		given(message.stopReason()).willReturn(Optional.of(stopReason));
		given(message.usage()).willReturn(usage);

		return message;
	}

	private Message createMockMessage(String text, StopReason stopReason) {
		TextBlock textBlock = mock(TextBlock.class);
		given(textBlock.text()).willReturn(text);

		ContentBlock contentBlock = mock(ContentBlock.class);
		given(contentBlock.isText()).willReturn(true);
		given(contentBlock.isToolUse()).willReturn(false);
		given(contentBlock.asText()).willReturn(textBlock);

		Usage usage = mock(Usage.class);
		given(usage.inputTokens()).willReturn(10L);
		given(usage.outputTokens()).willReturn(20L);

		Message message = mock(Message.class);
		given(message.id()).willReturn("msg_123");
		given(message.model()).willReturn(Model.CLAUDE_SONNET_4_6);
		given(message.content()).willReturn(List.of(contentBlock));
		given(message.stopReason()).willReturn(Optional.of(stopReason));
		given(message.usage()).willReturn(usage);

		return message;
	}

	private Message createMockMessageWithToolUse(String toolId, String toolName, JsonValue input,
			StopReason stopReason) {
		ToolUseBlock toolUseBlock = mock(ToolUseBlock.class);
		given(toolUseBlock.id()).willReturn(toolId);
		given(toolUseBlock.name()).willReturn(toolName);
		given(toolUseBlock._input()).willReturn(input);

		ContentBlock contentBlock = mock(ContentBlock.class);
		given(contentBlock.isText()).willReturn(false);
		given(contentBlock.isToolUse()).willReturn(true);
		given(contentBlock.asToolUse()).willReturn(toolUseBlock);

		Usage usage = mock(Usage.class);
		given(usage.inputTokens()).willReturn(15L);
		given(usage.outputTokens()).willReturn(25L);

		Message message = mock(Message.class);
		given(message.id()).willReturn("msg_456");
		given(message.model()).willReturn(Model.CLAUDE_SONNET_4_6);
		given(message.content()).willReturn(List.of(contentBlock));
		given(message.stopReason()).willReturn(Optional.of(stopReason));
		given(message.usage()).willReturn(usage);

		return message;
	}

	@SuppressWarnings("unchecked")
	private void givenStream(List<RawMessageStreamEvent> events) {
		StreamResponse<RawMessageStreamEvent> streamResponse = mock(StreamResponse.class);
		given(streamResponse.stream()).willReturn(events.stream());

		HttpResponseFor<StreamResponse<RawMessageStreamEvent>> rawResponse = mock(HttpResponseFor.class);
		given(rawResponse.parse()).willReturn(streamResponse);
		given(rawResponse.headers()).willReturn(Headers.builder().build());

		given(this.messageServiceWithRawResponse.createStreaming(any(MessageCreateParams.class),
				any(RequestOptions.class)))
			.willReturn(rawResponse);
	}

	private RawMessageStreamEvent textStartEvent(long index) {
		TextBlock textBlock = mock(TextBlock.class);
		return RawMessageStreamEvent
			.ofContentBlockStart(RawContentBlockStartEvent.builder().contentBlock(textBlock).index(index).build());
	}

	private RawMessageStreamEvent textDeltaEvent(String text, long index) {
		return RawMessageStreamEvent
			.ofContentBlockDelta(RawContentBlockDeltaEvent.builder().textDelta(text).index(index).build());
	}

	private RawMessageStreamEvent messageStartEvent() {
		return messageStartEvent(10L, null, null);
	}

	private RawMessageStreamEvent messageStartEvent(long inputTokens, @Nullable Long cacheRead,
			@Nullable Long cacheWrite) {
		Usage usage = mock(Usage.class);
		given(usage.inputTokens()).willReturn(inputTokens);
		given(usage.cacheReadInputTokens()).willReturn(Optional.ofNullable(cacheRead));
		given(usage.cacheCreationInputTokens()).willReturn(Optional.ofNullable(cacheWrite));

		Message message = mock(Message.class);
		given(message.id()).willReturn("msg_stream");
		given(message.model()).willReturn(Model.CLAUDE_SONNET_4_6);
		given(message.usage()).willReturn(usage);

		return RawMessageStreamEvent.ofMessageStart(RawMessageStartEvent.builder().message(message).build());
	}

	private RawMessageStreamEvent thinkingStartEvent() {
		ThinkingBlock thinkingBlock = mock(ThinkingBlock.class);
		return RawMessageStreamEvent
			.ofContentBlockStart(RawContentBlockStartEvent.builder().contentBlock(thinkingBlock).index(0L).build());
	}

	private RawMessageStreamEvent toolUseStartEvent(String id, String name) {
		return toolUseStartEvent(id, name, 1L);
	}

	private RawMessageStreamEvent toolUseStartEvent(String id, String name, long index) {
		ToolUseBlock toolUseBlock = mock(ToolUseBlock.class);
		given(toolUseBlock.id()).willReturn(id);
		given(toolUseBlock.name()).willReturn(name);

		return RawMessageStreamEvent
			.ofContentBlockStart(RawContentBlockStartEvent.builder().contentBlock(toolUseBlock).index(index).build());
	}

	private RawMessageStreamEvent thinkingDeltaEvent(String thinking) {
		return RawMessageStreamEvent
			.ofContentBlockDelta(RawContentBlockDeltaEvent.builder().thinkingDelta(thinking).index(0L).build());
	}

	private RawMessageStreamEvent signatureDeltaEvent(String signature) {
		return RawMessageStreamEvent
			.ofContentBlockDelta(RawContentBlockDeltaEvent.builder().signatureDelta(signature).index(0L).build());
	}

	private RawMessageStreamEvent inputJsonDeltaEvent(String partialJson) {
		return inputJsonDeltaEvent(partialJson, 1L);
	}

	private RawMessageStreamEvent inputJsonDeltaEvent(String partialJson, long index) {
		return RawMessageStreamEvent
			.ofContentBlockDelta(RawContentBlockDeltaEvent.builder().inputJsonDelta(partialJson).index(index).build());
	}

	private RawMessageStreamEvent contentBlockStopEvent(long index) {
		return RawMessageStreamEvent.ofContentBlockStop(RawContentBlockStopEvent.builder().index(index).build());
	}

	private RawMessageStreamEvent messageDeltaEvent(StopReason stopReason) {
		return messageDeltaEvent(stopReason, null, null);
	}

	private RawMessageStreamEvent messageDeltaEvent(StopReason stopReason, @Nullable Long cacheRead,
			@Nullable Long cacheWrite) {
		return messageDeltaEvent(stopReason, null, cacheRead, cacheWrite);
	}

	private RawMessageStreamEvent messageDeltaEvent(@Nullable StopReason stopReason, @Nullable Long inputTokens,
			@Nullable Long cacheRead, @Nullable Long cacheWrite) {
		return RawMessageStreamEvent.ofMessageDelta(RawMessageDeltaEvent.builder()
			.delta(RawMessageDeltaEvent.Delta.builder()
				.container(Optional.empty())
				.stopDetails(Optional.empty())
				.stopReason(Optional.ofNullable(stopReason))
				.stopSequence(Optional.empty())
				.build())
			.usage(MessageDeltaUsage.builder()
				.cacheCreationInputTokens(Optional.ofNullable(cacheWrite))
				.cacheReadInputTokens(Optional.ofNullable(cacheRead))
				.inputTokens(Optional.ofNullable(inputTokens))
				.outputTokens(5L)
				.outputTokensDetails(Optional.empty())
				.serverToolUse(Optional.empty())
				.build())
			.build());
	}

	@Test
	@SuppressWarnings("unchecked")
	void rateLimitHeadersArePopulatedInMetadata() {
		Message mockResponse = createMockMessage("OK", StopReason.END_TURN);
		given(this.messageService.create(any(MessageCreateParams.class))).willReturn(mockResponse);

		Instant resetAt = Instant.now().plus(30, ChronoUnit.SECONDS);
		Headers rateLimitHeaders = Headers.builder()
			.put("anthropic-ratelimit-requests-limit", "100")
			.put("anthropic-ratelimit-requests-remaining", "99")
			.put("anthropic-ratelimit-requests-reset", resetAt.toString())
			.put("anthropic-ratelimit-tokens-limit", "50000")
			.put("anthropic-ratelimit-tokens-remaining", "49000")
			.put("anthropic-ratelimit-tokens-reset", resetAt.toString())
			.build();

		given(this.messageServiceWithRawResponse.create(any(MessageCreateParams.class), any(RequestOptions.class)))
			.willAnswer(invocation -> {
				MessageCreateParams params = invocation.getArgument(0);
				Message message = this.messageService.create(params);
				HttpResponseFor<Message> rawResponse = mock(HttpResponseFor.class);
				given(rawResponse.parse()).willReturn(message);
				given(rawResponse.headers()).willReturn(rateLimitHeaders);
				return rawResponse;
			});

		ChatResponse response = this.chatModel.call(new Prompt("test"));

		ChatResponseMetadata metadata = response.getMetadata();
		RateLimit rateLimit = metadata.getRateLimit();
		assertThat(rateLimit).isNotNull();
		assertThat(rateLimit.getRequestsLimit()).isEqualTo(100L);
		assertThat(rateLimit.getRequestsRemaining()).isEqualTo(99L);
		assertThat(rateLimit.getRequestsReset()).isNotNull().isPositive();
		assertThat(rateLimit.getTokensLimit()).isEqualTo(50000L);
		assertThat(rateLimit.getTokensRemaining()).isEqualTo(49000L);
		assertThat(rateLimit.getTokensReset()).isNotNull().isPositive();
	}

	@Test
	@SuppressWarnings("unchecked")
	void streamingReadsEventsOnBoundedElasticWhenDemandComesFromAnotherThread() throws Exception {
		// The stream is a blocking read, so it must stay on boundedElastic workers even
		// when the subscriber asks for more from its own thread, such as an event loop.
		Set<String> readingThreads = ConcurrentHashMap.newKeySet();
		List<RawMessageStreamEvent> events = List.of(messageStartEvent(), thinkingStartEvent(), thinkingDeltaEvent("a"),
				thinkingDeltaEvent("b"), thinkingDeltaEvent("c"), thinkingDeltaEvent("d"));
		StreamResponse<RawMessageStreamEvent> streamResponse = mock(StreamResponse.class);
		given(streamResponse.stream())
			.willReturn(events.stream().peek(event -> readingThreads.add(Thread.currentThread().getName())));

		HttpResponseFor<StreamResponse<RawMessageStreamEvent>> rawResponse = mock(HttpResponseFor.class);
		given(rawResponse.parse()).willReturn(streamResponse);
		given(rawResponse.headers()).willReturn(Headers.builder().build());
		given(this.messageServiceWithRawResponse.createStreaming(any(MessageCreateParams.class),
				any(RequestOptions.class)))
			.willReturn(rawResponse);

		CountDownLatch done = new CountDownLatch(1);
		this.chatModel.stream(new Prompt("test")).subscribe(new BaseSubscriber<>() {

			@Override
			protected void hookOnSubscribe(Subscription subscription) {
				request(1);
			}

			@Override
			protected void hookOnNext(ChatResponse value) {
				new Thread(() -> request(1), "consumer").start();
			}

			@Override
			protected void hookFinally(SignalType type) {
				done.countDown();
			}

		});

		assertThat(done.await(5, TimeUnit.SECONDS)).isTrue();
		assertThat(readingThreads).isNotEmpty().allSatisfy(name -> assertThat(name).startsWith("boundedElastic-"));
	}

	@Test
	@SuppressWarnings("unchecked")
	void streamingClosesStreamResponse() {
		StreamResponse<RawMessageStreamEvent> streamResponse = mock(StreamResponse.class);
		given(streamResponse.stream()).willReturn(Stream.empty());

		HttpResponseFor<StreamResponse<RawMessageStreamEvent>> rawResponse = mock(HttpResponseFor.class);
		given(rawResponse.parse()).willReturn(streamResponse);
		given(rawResponse.headers()).willReturn(Headers.builder().build());

		given(this.messageServiceWithRawResponse.createStreaming(any(MessageCreateParams.class),
				any(RequestOptions.class)))
			.willReturn(rawResponse);

		this.chatModel.stream(new Prompt("test")).collectList().block();

		// The blocking StreamResponse must be released once the stream terminates.
		// close() runs in the doFinally callback on the boundedElastic worker, which
		// can lag block() returning, so allow a short window.
		verify(streamResponse, timeout(1000)).close();
	}

	@Test
	@SuppressWarnings("unchecked")
	void streamingClosesResponseThatArrivesAfterCancel() throws Exception {
		HttpResponseFor<StreamResponse<RawMessageStreamEvent>> rawResponse = mock(HttpResponseFor.class);
		CountDownLatch requestSent = new CountDownLatch(1);
		CountDownLatch cancelled = new CountDownLatch(1);
		given(this.messageServiceWithRawResponse.createStreaming(any(MessageCreateParams.class),
				any(RequestOptions.class)))
			.willAnswer(invocation -> {
				requestSent.countDown();
				// Like a blocking socket read, waiting for the response ignores the
				// interrupt that the cancel sends to the worker.
				while (true) {
					try {
						cancelled.await();
						return rawResponse;
					}
					catch (InterruptedException ex) {
						// keep waiting
					}
				}
			});

		Disposable subscription = this.chatModel.stream(new Prompt("test")).subscribe();
		assertThat(requestSent.await(5, TimeUnit.SECONDS)).isTrue();
		subscription.dispose();
		cancelled.countDown();

		verify(rawResponse, timeout(1000)).close();
	}

	@Test
	@SuppressWarnings("unchecked")
	void streamingUsesAsyncClientWhenOneIsSet() {
		StreamResponse<RawMessageStreamEvent> streamResponse = mock(StreamResponse.class);
		given(streamResponse.stream()).willReturn(Stream.empty());
		HttpResponseFor<StreamResponse<RawMessageStreamEvent>> rawResponse = mock(HttpResponseFor.class);
		given(rawResponse.parse()).willReturn(streamResponse);
		given(rawResponse.headers()).willReturn(Headers.builder().build());

		AnthropicClientAsync anthropicClientAsync = mock(AnthropicClientAsync.class);
		MessageServiceAsync messageServiceAsync = mock(MessageServiceAsync.class);
		MessageServiceAsync.WithRawResponse messageServiceAsyncWithRawResponse = mock(
				MessageServiceAsync.WithRawResponse.class);
		given(anthropicClientAsync.messages()).willReturn(messageServiceAsync);
		given(messageServiceAsync.withRawResponse()).willReturn(messageServiceAsyncWithRawResponse);
		given(messageServiceAsyncWithRawResponse.createStreaming(any(MessageCreateParams.class),
				any(RequestOptions.class)))
			.willReturn(CompletableFuture.completedFuture(rawResponse));

		AnthropicChatModel model = AnthropicChatModel.builder()
			.anthropicClient(this.anthropicClient)
			.anthropicClientAsync(anthropicClientAsync)
			.options(AnthropicChatOptions.builder().model(Model.CLAUDE_SONNET_4_6).maxTokens(1024).build())
			.build();

		model.stream(new Prompt("test")).collectList().block();

		verify(messageServiceAsyncWithRawResponse).createStreaming(any(MessageCreateParams.class),
				any(RequestOptions.class));
		verify(this.messageServiceWithRawResponse, never()).createStreaming(any(MessageCreateParams.class),
				any(RequestOptions.class));
	}

	@Test
	@SuppressWarnings("unchecked")
	void streamingAttachesRateLimitHeadersToResponse() {
		Instant resetAt = Instant.now().plus(30, ChronoUnit.SECONDS);
		Headers rateLimitHeaders = Headers.builder()
			.put("anthropic-ratelimit-requests-limit", "100")
			.put("anthropic-ratelimit-requests-remaining", "99")
			.put("anthropic-ratelimit-requests-reset", resetAt.toString())
			.put("anthropic-ratelimit-tokens-limit", "50000")
			.put("anthropic-ratelimit-tokens-remaining", "49000")
			.put("anthropic-ratelimit-tokens-reset", resetAt.toString())
			.build();

		// A message_delta event carries the final usage and triggers the metadata
		// build that attaches the captured rate limit. The SDK builders require every
		// field to be set explicitly, hence the Optional.empty() plumbing.
		RawMessageStreamEvent messageDelta = RawMessageStreamEvent.ofMessageDelta(RawMessageDeltaEvent.builder()
			.delta(RawMessageDeltaEvent.Delta.builder()
				.container(Optional.empty())
				.stopDetails(Optional.empty())
				.stopReason(StopReason.END_TURN)
				.stopSequence(Optional.empty())
				.build())
			.usage(MessageDeltaUsage.builder()
				.cacheCreationInputTokens(Optional.empty())
				.cacheReadInputTokens(Optional.empty())
				.inputTokens(Optional.empty())
				.outputTokens(5L)
				.outputTokensDetails(Optional.empty())
				.serverToolUse(Optional.empty())
				.build())
			.build());

		StreamResponse<RawMessageStreamEvent> streamResponse = mock(StreamResponse.class);
		given(streamResponse.stream()).willReturn(Stream.of(messageDelta));

		HttpResponseFor<StreamResponse<RawMessageStreamEvent>> rawResponse = mock(HttpResponseFor.class);
		given(rawResponse.parse()).willReturn(streamResponse);
		given(rawResponse.headers()).willReturn(rateLimitHeaders);

		given(this.messageServiceWithRawResponse.createStreaming(any(MessageCreateParams.class),
				any(RequestOptions.class)))
			.willReturn(rawResponse);

		List<ChatResponse> responses = this.chatModel.stream(new Prompt("test")).collectList().block();

		assertThat(responses).isNotNull();
		ChatResponse responseWithRateLimit = responses.stream()
			.filter(response -> response.getMetadata().getRateLimit() instanceof AnthropicRateLimit)
			.findFirst()
			.orElse(null);

		assertThat(responseWithRateLimit).as("The message_delta chunk should carry rate-limit metadata").isNotNull();
		RateLimit rateLimit = responseWithRateLimit.getMetadata().getRateLimit();
		assertThat(rateLimit.getRequestsLimit()).isEqualTo(100L);
		assertThat(rateLimit.getRequestsRemaining()).isEqualTo(99L);
		assertThat(rateLimit.getTokensLimit()).isEqualTo(50000L);
		assertThat(rateLimit.getTokensRemaining()).isEqualTo(49000L);
	}

	@Test
	void citationDocumentsAreSentOnlyInFirstUserMessage() {
		Message mockResponse = createMockMessage("Answer", StopReason.END_TURN);
		given(this.messageService.create(any(MessageCreateParams.class))).willReturn(mockResponse);

		AnthropicCitationDocument document = AnthropicCitationDocument.builder()
			.plainText("Reference material")
			.title("Reference")
			.citationsEnabled(true)
			.build();
		AnthropicChatOptions options = AnthropicChatOptions.builder().citationDocuments(document).build();

		UserMessage user1 = new UserMessage("First question");
		AssistantMessage assistant1 = new AssistantMessage("First answer");
		UserMessage user2 = new UserMessage("Second question");

		this.chatModel.call(new Prompt(List.of(user1, assistant1, user2), options));

		ArgumentCaptor<MessageCreateParams> captor = ArgumentCaptor.forClass(MessageCreateParams.class);
		verify(this.messageService).create(captor.capture());

		List<MessageParam> messages = captor.getValue().messages();
		assertThat(messages).hasSize(3);

		List<ContentBlockParam> firstUserBlocks = messages.get(0).content().blockParams().orElseThrow();
		assertThat(firstUserBlocks).hasSize(2);
		assertThat(firstUserBlocks.get(0).isDocument()).isTrue();
		assertThat(firstUserBlocks.get(1).asText().text()).isEqualTo("First question");

		assertThat(messages.get(2).content().string()).contains("Second question");
		assertThat(messages.get(2).content().blockParams()).isEmpty();

		long documentBlocks = messages.stream()
			.flatMap(message -> message.content().blockParams().stream().flatMap(List::stream))
			.filter(ContentBlockParam::isDocument)
			.count();
		assertThat(documentBlocks).isEqualTo(1);
	}

	@Test
	void citationDocumentCacheBreakpointPerStrategy() {
		assertThat(lastDocumentHasCacheControl(AnthropicCacheStrategy.NONE)).isFalse();
		assertThat(lastDocumentHasCacheControl(AnthropicCacheStrategy.TOOLS_ONLY)).isFalse();
		assertThat(lastDocumentHasCacheControl(AnthropicCacheStrategy.SYSTEM_ONLY)).isTrue();
		assertThat(lastDocumentHasCacheControl(AnthropicCacheStrategy.SYSTEM_AND_TOOLS)).isTrue();
		assertThat(lastDocumentHasCacheControl(AnthropicCacheStrategy.CONVERSATION_HISTORY)).isTrue();
	}

	@Test
	void citationDocumentCacheBreakpointGoesOnLastDocumentOnly() {
		AnthropicCitationDocument first = AnthropicCitationDocument.builder().plainText("First").build();
		AnthropicCitationDocument second = AnthropicCitationDocument.builder().plainText("Second").build();
		AnthropicChatOptions options = AnthropicChatOptions.builder()
			.citationDocuments(first, second)
			.cacheOptions(AnthropicCacheOptions.builder().strategy(AnthropicCacheStrategy.SYSTEM_ONLY).build())
			.build();

		MessageCreateParams request = this.chatModel.createRequest(new Prompt("Question", options), false);

		List<ContentBlockParam> blocks = request.messages().get(0).content().blockParams().orElseThrow();
		assertThat(blocks).hasSize(3);
		assertThat(blocks.get(0).asDocument().cacheControl()).isEmpty();
		assertThat(blocks.get(1).asDocument().cacheControl()).isPresent();
		// SYSTEM_ONLY does not cache the user text
		assertThat(blocks.get(2).asText().cacheControl()).isEmpty();
	}

	@Test
	void citationDocumentAndUserTextBothCachedUnderConversationHistory() {
		// Batch Q&A over the same document: each request is a fresh single-turn
		// prompt, so the document breakpoint is what produces cache hits across
		// requests while the user text breakpoint changes every time.
		AnthropicCitationDocument document = AnthropicCitationDocument.builder().plainText("Reference").build();
		AnthropicChatOptions options = AnthropicChatOptions.builder()
			.citationDocuments(document)
			.cacheOptions(AnthropicCacheOptions.builder().strategy(AnthropicCacheStrategy.CONVERSATION_HISTORY).build())
			.build();

		MessageCreateParams request = this.chatModel.createRequest(new Prompt("Question", options), false);

		List<ContentBlockParam> blocks = request.messages().get(0).content().blockParams().orElseThrow();
		assertThat(blocks).hasSize(2);
		assertThat(blocks.get(0).asDocument().cacheControl()).isPresent();
		assertThat(blocks.get(1).asText().cacheControl()).isPresent();
	}

	@Test
	void citationDocumentBreakpointTakesPrecedenceOverToolDefinitions() {
		// System, document, last user text, and last tool result each take a
		// breakpoint, which is all four. Tool definitions are resolved last and get
		// none. That is harmless: tools precede the system prompt in the request and
		// are inside the prefix cached by the system breakpoint.
		AnthropicCitationDocument document = AnthropicCitationDocument.builder().plainText("Reference").build();
		AnthropicCacheOptions cacheOptions = AnthropicCacheOptions.builder()
			.strategy(AnthropicCacheStrategy.CONVERSATION_HISTORY)
			.cacheToolResults(true)
			.build();
		AnthropicChatOptions options = AnthropicChatOptions.builder()
			.citationDocuments(document)
			.cacheOptions(cacheOptions)
			.toolCallbacks(List.of(new TestToolCallback("getWeather")))
			.build();

		List<org.springframework.ai.chat.messages.Message> messages = new java.util.ArrayList<>();
		messages.add(new SystemMessage("You are a helpful assistant."));
		messages.addAll(toolCallingConversation());

		MessageCreateParams request = this.chatModel.createRequest(new Prompt(messages, options), false);

		assertThat(request.system().orElseThrow().asTextBlockParams().get(0).cacheControl()).isPresent();

		List<ContentBlockParam> firstUserBlocks = request.messages().get(0).content().blockParams().orElseThrow();
		assertThat(firstUserBlocks.get(0).asDocument().cacheControl()).isPresent();
		assertThat(firstUserBlocks.get(1).asText().cacheControl()).isPresent();

		assertThat(lastToolResultBlock(request).cacheControl()).isPresent();

		List<ToolUnion> tools = request.tools().orElseThrow();
		assertThat(tools).hasSize(1);
		assertThat(tools.get(0).asTool().cacheControl()).isEmpty();
	}

	@Test
	void toolInputSchemaKeepsDefsForReusedTypes() throws Exception {
		Method method = SchemaTestTools.class.getDeclaredMethod("bookFlight", Flight.class);
		String inputSchema = JsonSchemaGenerator.generateForMethodInput(method);
		AnthropicChatOptions options = AnthropicChatOptions.builder()
			.toolCallbacks(List.of(new TestToolCallback("bookFlight", inputSchema)))
			.build();

		MessageCreateParams request = this.chatModel.createRequest(new Prompt("Book a flight", options), false);

		JsonNode sentSchema = sentInputSchema(request);
		assertThat(sentSchema.at("/properties/flight/properties/origin/$ref").asString()).isEqualTo("#/$defs/City");
		assertThat(sentSchema.at("/properties/flight/properties/destination/$ref").asString())
			.isEqualTo("#/$defs/City");
		assertThat(sentSchema.at("/$defs/City/properties/name/type").asString()).isEqualTo("string");
	}

	@Test
	void toolInputSchemaKeepsDefsForRecursiveTypes() throws Exception {
		Method method = SchemaTestTools.class.getDeclaredMethod("searchBooks", BookQuery.class);
		String inputSchema = JsonSchemaGenerator.generateForMethodInput(method);
		AnthropicChatOptions options = AnthropicChatOptions.builder()
			.toolCallbacks(List.of(new TestToolCallback("searchBooks", inputSchema)))
			.build();

		MessageCreateParams request = this.chatModel.createRequest(new Prompt("Find books", options), false);

		JsonNode sentSchema = sentInputSchema(request);
		assertThat(sentSchema.at("/properties/query/properties/filters/items/$ref").asString())
			.isEqualTo("#/$defs/Filter");
		assertThat(sentSchema.at("/$defs/Filter/properties/field/type").asString()).isEqualTo("string");
		assertThat(sentSchema.at("/$defs/Filter/properties/children/items/$ref").asString())
			.isEqualTo("#/$defs/Filter");
	}

	@Test
	void toolInputSchemaKeepsDefinitionsUsedByReferences() {
		String inputSchema = """
				{
					"type": "object",
					"properties": {
						"billing": {"$ref": "#/definitions/Address"},
						"shipping": {"$ref": "#/definitions/Address"}
					},
					"required": ["billing", "shipping"],
					"definitions": {
						"Address": {"type": "object", "properties": {"street": {"type": "string"}}}
					}
				}
				""";
		AnthropicChatOptions options = AnthropicChatOptions.builder()
			.toolCallbacks(List.of(new TestToolCallback("book", inputSchema)))
			.build();

		MessageCreateParams request = this.chatModel.createRequest(new Prompt("Book it", options), false);

		JsonNode sentSchema = sentInputSchema(request);
		assertThat(sentSchema.at("/properties/billing/$ref").asString()).isEqualTo("#/definitions/Address");
		assertThat(sentSchema.at("/properties/shipping/$ref").asString()).isEqualTo("#/definitions/Address");
		assertThat(sentSchema.at("/definitions/Address/properties/street/type").asString()).isEqualTo("string");
	}

	@Test
	void toolInputSchemaKeepsRootKeywordsExceptSchema() {
		String inputSchema = """
				{
					"$schema": "https://json-schema.org/draft/2020-12/schema",
					"type": "object",
					"title": "bookArguments",
					"properties": {"seat": {"type": "string"}},
					"required": ["seat"],
					"additionalProperties": false
				}
				""";
		AnthropicChatOptions options = AnthropicChatOptions.builder()
			.toolCallbacks(List.of(new TestToolCallback("book", inputSchema)))
			.build();

		MessageCreateParams request = this.chatModel.createRequest(new Prompt("Book it", options), false);

		JsonNode sentSchema = sentInputSchema(request);
		assertThat(sentSchema.has("$schema")).isFalse();
		assertThat(sentSchema.path("type").asString()).isEqualTo("object");
		assertThat(sentSchema.path("title").asString()).isEqualTo("bookArguments");
		assertThat(sentSchema.path("properties").has("seat")).isTrue();
		assertThat(sentSchema.path("required").get(0).asString()).isEqualTo("seat");
		assertThat(sentSchema.path("additionalProperties")).isEqualTo(BooleanNode.FALSE);
	}

	private static JsonNode sentInputSchema(MessageCreateParams request) {
		Tool.InputSchema inputSchema = request.tools().orElseThrow().get(0).asTool().inputSchema();
		return JsonMapper.shared().valueToTree(JsonValue.from(inputSchema).convert(Map.class));
	}

	private boolean lastDocumentHasCacheControl(AnthropicCacheStrategy strategy) {
		AnthropicCitationDocument document = AnthropicCitationDocument.builder().plainText("Reference").build();
		AnthropicChatOptions options = AnthropicChatOptions.builder()
			.citationDocuments(document)
			.cacheOptions(AnthropicCacheOptions.builder().strategy(strategy).build())
			.build();

		MessageCreateParams request = this.chatModel.createRequest(new Prompt("Question", options), false);

		List<ContentBlockParam> blocks = request.messages().get(0).content().blockParams().orElseThrow();
		return blocks.get(0).asDocument().cacheControl().isPresent();
	}

	static class TestToolCallback implements ToolCallback {

		private final ToolDefinition toolDefinition;

		TestToolCallback(String name) {
			this(name, "{}");
		}

		TestToolCallback(String name, String inputSchema) {
			this.toolDefinition = DefaultToolDefinition.builder().name(name).inputSchema(inputSchema).build();
		}

		@Override
		public ToolDefinition getToolDefinition() {
			return this.toolDefinition;
		}

		@Override
		public String call(String toolInput) {
			return "Mission accomplished!";
		}

	}

	record BookQuery(List<Filter> filters) {
	}

	record Filter(String field, List<Filter> children) {
	}

	record Flight(City origin, City destination) {
	}

	record City(String name) {
	}

	static class SchemaTestTools {

		void searchBooks(BookQuery query) {
		}

		void bookFlight(Flight flight) {
		}

	}

}
