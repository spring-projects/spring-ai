/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.client.advisor;

import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import reactor.core.publisher.Flux;

import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.messages.part.MediaPart;
import org.springframework.ai.chat.messages.part.MessagePart;
import org.springframework.ai.chat.messages.part.OpaquePayload;
import org.springframework.ai.chat.messages.part.ReasoningPart;
import org.springframework.ai.chat.messages.part.TextPart;
import org.springframework.ai.chat.messages.part.ToolCallPart;
import org.springframework.ai.chat.messages.part.ToolResultPart;
import org.springframework.ai.chat.messages.part.UnknownPart;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.model.GuardrailRefusal;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.content.Media;
import org.springframework.ai.minimization.DataMinimizationPolicy;
import org.springframework.ai.minimization.RegexSensitiveDataDetector;
import org.springframework.ai.minimization.ReplacementStyle;
import org.springframework.util.MimeTypeUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests for {@link DataMinimizationAdvisor}.
 *
 * @author Lordwill Kandiro
 */
class DataMinimizationAdvisorTests {

	@Test
	void masksUserMessageBeforeNextAdvisor() {
		DataMinimizationAdvisor advisor = maskingAdvisor();
		CallAdvisorChain chain = mock(CallAdvisorChain.class);
		when(chain.nextCall(any())).thenReturn(okResponse());

		advisor.adviseCall(requestWithEmail(), chain);

		ArgumentCaptor<ChatClientRequest> captor = ArgumentCaptor.forClass(ChatClientRequest.class);
		verify(chain).nextCall(captor.capture());
		assertThat(captor.getValue().prompt().getUserMessage().getText()).isEqualTo("email me at [REDACTED:email]");
		assertThat(captor.getValue().context()).containsEntry(DataMinimizationAdvisor.CONTEXT_MATCH_COUNT, 1);
	}

	@Test
	void sanitizesJsonToolResultWithoutBreakingSyntax() {
		DataMinimizationAdvisor advisor = maskingAdvisor();
		CallAdvisorChain chain = mock(CallAdvisorChain.class);
		when(chain.nextCall(any())).thenReturn(okResponse());
		ToolResponseMessage toolResponse = ToolResponseMessage.builder()
			.responses(List.of(new ToolResponseMessage.ToolResponse("1", "lookup",
					"{\"email\":\"ada\\u0040example.com\",\"card\":4111111111111111}")))
			.build();
		ChatClientRequest request = ChatClientRequest.builder()
			.prompt(new Prompt(List.of(new UserMessage("continue"), toolResponse)))
			.build();

		advisor.adviseCall(request, chain);

		ArgumentCaptor<ChatClientRequest> captor = ArgumentCaptor.forClass(ChatClientRequest.class);
		verify(chain).nextCall(captor.capture());
		ToolResponseMessage sanitized = (ToolResponseMessage) captor.getValue().prompt().getInstructions().get(1);
		assertThat(sanitized.getResponses().get(0).responseData()).contains("[REDACTED:email]")
			.contains("\"card\":\"[REDACTED:credit_card]\"")
			.doesNotContain("example.com")
			.doesNotContain("4111111111111111");
	}

	@Test
	void masksToolResponseText() {
		DataMinimizationAdvisor advisor = maskingAdvisor();
		CallAdvisorChain chain = mock(CallAdvisorChain.class);
		when(chain.nextCall(any())).thenReturn(okResponse());
		ToolResponseMessage toolResponse = ToolResponseMessage.builder()
			.responses(List.of(new ToolResponseMessage.ToolResponse("1", "lookup", "contact ada@example.com")))
			.build();
		ChatClientRequest request = ChatClientRequest.builder()
			.prompt(new Prompt(List.of(new UserMessage("continue"), toolResponse)))
			.build();

		advisor.adviseCall(request, chain);

		ArgumentCaptor<ChatClientRequest> captor = ArgumentCaptor.forClass(ChatClientRequest.class);
		verify(chain).nextCall(captor.capture());
		ToolResponseMessage sanitized = (ToolResponseMessage) captor.getValue().prompt().getInstructions().get(1);
		assertThat(sanitized.getResponses().get(0).responseData()).isEqualTo("contact [REDACTED:email]");
	}

	@Test
	void failClosedReturnsGuardrailRefusal() {
		DataMinimizationAdvisor advisor = DataMinimizationAdvisor.builder(failClosedPolicy())
			.failureResponse("blocked")
			.build();
		CallAdvisorChain chain = mock(CallAdvisorChain.class);

		ChatClientResponse response = advisor.adviseCall(
				ChatClientRequest.builder().prompt(new Prompt(new UserMessage("ada@example.com"))).build(), chain);

		assertThat(response.chatResponse()).isNotNull();
		assertThat(response.chatResponse().getResult().getOutput().getText()).isEqualTo("blocked");
		assertThat(GuardrailRefusal.isRefusal(response.chatResponse())).isTrue();
		verify(chain, never()).nextCall(any());
	}

	@Test
	void masksUserMessageOnStreamPath() {
		DataMinimizationAdvisor advisor = maskingAdvisor();
		StreamAdvisorChain chain = mock(StreamAdvisorChain.class);
		when(chain.nextStream(any())).thenReturn(Flux.just(okResponse()));

		advisor.adviseStream(requestWithEmail(), chain).blockLast();

		ArgumentCaptor<ChatClientRequest> captor = ArgumentCaptor.forClass(ChatClientRequest.class);
		verify(chain).nextStream(captor.capture());
		assertThat(captor.getValue().prompt().getUserMessage().getText()).isEqualTo("email me at [REDACTED:email]");
	}

	@Test
	void failClosedBlocksStreamPath() {
		DataMinimizationAdvisor advisor = DataMinimizationAdvisor.builder(failClosedPolicy())
			.failureResponse("blocked")
			.build();
		StreamAdvisorChain chain = mock(StreamAdvisorChain.class);

		ChatClientResponse response = advisor
			.adviseStream(ChatClientRequest.builder().prompt(new Prompt(new UserMessage("ada@example.com"))).build(),
					chain)
			.blockLast();

		assertThat(response).isNotNull();
		assertThat(response.chatResponse()).isNotNull();
		assertThat(GuardrailRefusal.isRefusal(response.chatResponse())).isTrue();
		verify(chain, never()).nextStream(any());
	}

	@Test
	void removesMatchesInUserMessage() {
		DataMinimizationAdvisor advisor = DataMinimizationAdvisor
			.builder(DataMinimizationPolicy.builder()
				.detector(RegexSensitiveDataDetector.defaults())
				.replacement(ReplacementStyle.REMOVE)
				.build())
			.build();
		CallAdvisorChain chain = mock(CallAdvisorChain.class);
		when(chain.nextCall(any())).thenReturn(okResponse());

		advisor.adviseCall(requestWithEmail(), chain);

		ArgumentCaptor<ChatClientRequest> captor = ArgumentCaptor.forClass(ChatClientRequest.class);
		verify(chain).nextCall(captor.capture());
		assertThat(captor.getValue().prompt().getUserMessage().getText()).isEqualTo("email me at ");
	}

	@Test
	void masksEscapedSecretInSystemMessage() {
		DataMinimizationAdvisor advisor = maskingAdvisor();
		CallAdvisorChain chain = mock(CallAdvisorChain.class);
		when(chain.nextCall(any())).thenReturn(okResponse());
		ChatClientRequest request = ChatClientRequest.builder()
			.prompt(new Prompt(List.of(new SystemMessage("{\"q\":\"ada\\u0040example.com\"}"), new UserMessage("hi"))))
			.build();

		advisor.adviseCall(request, chain);

		ArgumentCaptor<ChatClientRequest> captor = ArgumentCaptor.forClass(ChatClientRequest.class);
		verify(chain).nextCall(captor.capture());
		assertThat(captor.getValue().prompt().getInstructions().get(0).getText()).doesNotContain("example.com");
	}

	@Test
	void masksSystemMessage() {
		DataMinimizationAdvisor advisor = maskingAdvisor();
		CallAdvisorChain chain = mock(CallAdvisorChain.class);
		when(chain.nextCall(any())).thenReturn(okResponse());
		ChatClientRequest request = ChatClientRequest.builder()
			.prompt(new Prompt(List.of(new SystemMessage("reach ada@example.com"), new UserMessage("hi"))))
			.build();

		advisor.adviseCall(request, chain);

		ArgumentCaptor<ChatClientRequest> captor = ArgumentCaptor.forClass(ChatClientRequest.class);
		verify(chain).nextCall(captor.capture());
		assertThat(captor.getValue().prompt().getInstructions().get(0).getText()).isEqualTo("reach [REDACTED:email]");
	}

	@Test
	void masksAssistantToolCallArguments() {
		DataMinimizationAdvisor advisor = maskingAdvisor();
		CallAdvisorChain chain = mock(CallAdvisorChain.class);
		when(chain.nextCall(any())).thenReturn(okResponse());
		AssistantMessage assistant = AssistantMessage.builder()
			.content("let me look that up")
			.toolCalls(List.of(new AssistantMessage.ToolCall("1", "function", "lookup", "{\"q\":\"ada@example.com\"}")))
			.build();
		ChatClientRequest request = ChatClientRequest.builder()
			.prompt(new Prompt(List.of(new UserMessage("continue"), assistant)))
			.build();

		advisor.adviseCall(request, chain);

		ArgumentCaptor<ChatClientRequest> captor = ArgumentCaptor.forClass(ChatClientRequest.class);
		verify(chain).nextCall(captor.capture());
		AssistantMessage sanitized = (AssistantMessage) captor.getValue().prompt().getInstructions().get(1);
		assertThat(sanitized.getToolCalls().get(0).arguments()).isEqualTo("{\"q\":\"[REDACTED:email]\"}");
	}

	@Test
	void keepsToolCallArgumentsValidJson() {
		DataMinimizationAdvisor advisor = maskingAdvisor();
		CallAdvisorChain chain = mock(CallAdvisorChain.class);
		when(chain.nextCall(any())).thenReturn(okResponse());
		AssistantMessage assistant = AssistantMessage.builder()
			.toolCalls(List.of(new AssistantMessage.ToolCall("1", "function", "lookup",
					"{\"card\":4111111111111111,\"q\":\"token=abcdefghijklmnop1234\"}")))
			.build();
		ChatClientRequest request = ChatClientRequest.builder()
			.prompt(new Prompt(List.of(new UserMessage("continue"), assistant)))
			.build();

		advisor.adviseCall(request, chain);

		ArgumentCaptor<ChatClientRequest> captor = ArgumentCaptor.forClass(ChatClientRequest.class);
		verify(chain).nextCall(captor.capture());
		AssistantMessage sanitized = (AssistantMessage) captor.getValue().prompt().getInstructions().get(1);
		String arguments = sanitized.getToolCalls().get(0).arguments();
		assertThat(arguments).contains("\"card\":\"[REDACTED:credit_card]\"")
			.contains("[REDACTED:api_key_generic]")
			.doesNotContain("4111111111111111");
	}

	@Test
	void masksUnsignedReasoning() {
		DataMinimizationAdvisor advisor = maskingAdvisor();
		CallAdvisorChain chain = mock(CallAdvisorChain.class);
		when(chain.nextCall(any())).thenReturn(okResponse());
		AssistantMessage assistant = AssistantMessage.builder()
			.reasoning(ReasoningPart.of("contact ada@example.com"))
			.content("done")
			.build();
		ChatClientRequest request = ChatClientRequest.builder()
			.prompt(new Prompt(List.of(new UserMessage("continue"), assistant)))
			.build();

		advisor.adviseCall(request, chain);

		ArgumentCaptor<ChatClientRequest> captor = ArgumentCaptor.forClass(ChatClientRequest.class);
		verify(chain).nextCall(captor.capture());
		AssistantMessage sanitized = (AssistantMessage) captor.getValue().prompt().getInstructions().get(1);
		assertThat(sanitized.getReasoning().get(0).text()).isEqualTo("contact [REDACTED:email]");
	}

	@Test
	void blocksReasoningPayloadThatContainsASecret() {
		DataMinimizationAdvisor advisor = maskingAdvisor();
		CallAdvisorChain chain = mock(CallAdvisorChain.class);
		AssistantMessage assistant = AssistantMessage.builder()
			.reasoning(new ReasoningPart("clean", null,
					new OpaquePayload("anthropic", "redacted_thinking", "contact ada@example.com"), Map.of()))
			.content("done")
			.build();

		ChatClientResponse response = advisor.adviseCall(
				ChatClientRequest.builder().prompt(new Prompt(List.of(new UserMessage("continue"), assistant))).build(),
				chain);

		assertThat(GuardrailRefusal.isRefusal(response.chatResponse())).isTrue();
		verify(chain, never()).nextCall(any());
	}

	@Test
	void doesNotKeepOriginalReasoningWhenMutateReplacesIt() {
		DataMinimizationAdvisor advisor = maskingAdvisor();
		CallAdvisorChain chain = mock(CallAdvisorChain.class);
		when(chain.nextCall(any())).thenReturn(okResponse());
		OverrideAssistantMessage assistant = OverrideAssistantMessage.builder()
			.reasoning(ReasoningPart.of("contact ada@example.com"))
			.content("done")
			.override("clean reasoning")
			.build();
		ChatClientRequest request = ChatClientRequest.builder()
			.prompt(new Prompt(List.of(new UserMessage("continue"), assistant)))
			.build();

		advisor.adviseCall(request, chain);

		ArgumentCaptor<ChatClientRequest> captor = ArgumentCaptor.forClass(ChatClientRequest.class);
		verify(chain).nextCall(captor.capture());
		AssistantMessage sanitized = (AssistantMessage) captor.getValue().prompt().getInstructions().get(1);
		assertThat(sanitized.getReasoning().get(0).text()).doesNotContain("ada@example.com");
	}

	@Test
	void blocksSignedReasoningThatContainsASecret() {
		DataMinimizationAdvisor advisor = maskingAdvisor();
		CallAdvisorChain chain = mock(CallAdvisorChain.class);
		AssistantMessage assistant = AssistantMessage.builder()
			.reasoning(new ReasoningPart("contact ada@example.com", null,
					new OpaquePayload("anthropic", "signature", "sig"), Map.of()))
			.content("done")
			.build();

		ChatClientResponse response = advisor.adviseCall(
				ChatClientRequest.builder().prompt(new Prompt(List.of(new UserMessage("continue"), assistant))).build(),
				chain);

		assertThat(GuardrailRefusal.isRefusal(response.chatResponse())).isTrue();
		verify(chain, never()).nextCall(any());
	}

	@Test
	void keepsMediaAndRewritesEveryTextPart() {
		DataMinimizationAdvisor advisor = maskingAdvisor();
		CallAdvisorChain chain = mock(CallAdvisorChain.class);
		when(chain.nextCall(any())).thenReturn(okResponse());
		UserMessage userMessage = UserMessage.builder()
			.parts(List.of(TextPart.of("first ada@example.com"), TextPart.of("second bob@example.com")))
			.media(Media.builder().mimeType(MimeTypeUtils.IMAGE_PNG).data(URI.create("https://ex.com/a.png")).build())
			.build();
		ChatClientRequest request = ChatClientRequest.builder().prompt(new Prompt(List.of(userMessage))).build();

		advisor.adviseCall(request, chain);

		ArgumentCaptor<ChatClientRequest> captor = ArgumentCaptor.forClass(ChatClientRequest.class);
		verify(chain).nextCall(captor.capture());
		UserMessage sanitized = (UserMessage) captor.getValue().prompt().getInstructions().get(0);
		List<TextPart> textParts = sanitized.getParts()
			.stream()
			.filter(TextPart.class::isInstance)
			.map(TextPart.class::cast)
			.toList();
		assertThat(textParts).extracting(TextPart::text)
			.containsExactly("first [REDACTED:email]", "second [REDACTED:email]");
		assertThat(sanitized.getMedia()).hasSize(1);
	}

	@Test
	void masksAssistantText() {
		DataMinimizationAdvisor advisor = maskingAdvisor();
		CallAdvisorChain chain = mock(CallAdvisorChain.class);
		when(chain.nextCall(any())).thenReturn(okResponse());
		ChatClientRequest request = ChatClientRequest.builder()
			.prompt(new Prompt(List.of(new UserMessage("continue"), new AssistantMessage("wrote ada@example.com"))))
			.build();

		advisor.adviseCall(request, chain);

		ArgumentCaptor<ChatClientRequest> captor = ArgumentCaptor.forClass(ChatClientRequest.class);
		verify(chain).nextCall(captor.capture());
		assertThat(captor.getValue().prompt().getInstructions().get(1).getText()).isEqualTo("wrote [REDACTED:email]");
	}

	@Test
	void redactsApiKeyJsonToolCallArguments() {
		DataMinimizationAdvisor advisor = maskingAdvisor();
		CallAdvisorChain chain = mock(CallAdvisorChain.class);
		when(chain.nextCall(any())).thenReturn(okResponse());
		AssistantMessage assistant = AssistantMessage.builder()
			.toolCalls(List
				.of(new AssistantMessage.ToolCall("1", "function", "lookup", "{\"api_key\":\"abcdefghijklmnop1234\"}")))
			.build();
		ChatClientRequest request = ChatClientRequest.builder()
			.prompt(new Prompt(List.of(new UserMessage("continue"), assistant)))
			.build();

		advisor.adviseCall(request, chain);

		ArgumentCaptor<ChatClientRequest> captor = ArgumentCaptor.forClass(ChatClientRequest.class);
		verify(chain).nextCall(captor.capture());
		AssistantMessage sanitized = (AssistantMessage) captor.getValue().prompt().getInstructions().get(1);
		assertThat(sanitized.getToolCalls().get(0).arguments())
			.isEqualTo("{\"api_key\":\"[REDACTED:api_key_generic]\"}");
	}

	@Test
	void blocksSignedToolCallArgumentsThatContainASecret() {
		DataMinimizationAdvisor advisor = maskingAdvisor();
		CallAdvisorChain chain = mock(CallAdvisorChain.class);
		ToolCallPart toolCall = new ToolCallPart(
				new AssistantMessage.ToolCall("1", "function", "lookup", "{\"q\":\"ada@example.com\"}"),
				new OpaquePayload("google", "thought_signature", "sig"), Map.of());
		AssistantMessage assistant = AssistantMessage.builder().parts(List.of(toolCall)).build();

		ChatClientResponse response = advisor.adviseCall(
				ChatClientRequest.builder().prompt(new Prompt(List.of(new UserMessage("continue"), assistant))).build(),
				chain);

		assertThat(GuardrailRefusal.isRefusal(response.chatResponse())).isTrue();
		verify(chain, never()).nextCall(any());
	}

	@Test
	void forwardsASignedToolCallThatRepeatsAMask() {
		DataMinimizationAdvisor advisor = maskingAdvisor();
		CallAdvisorChain chain = mock(CallAdvisorChain.class);
		ToolCallPart toolCall = new ToolCallPart(
				new AssistantMessage.ToolCall("1", "function", "lookup",
						"{\"api_key\":\"[REDACTED:api_key_generic]\"}"),
				new OpaquePayload("google", "thought_signature", "sig"), Map.of());
		AssistantMessage assistant = AssistantMessage.builder().parts(List.of(toolCall)).build();

		advisor.adviseCall(
				ChatClientRequest.builder().prompt(new Prompt(List.of(new UserMessage("continue"), assistant))).build(),
				chain);

		verify(chain).nextCall(any());
	}

	@Test
	void blocksToolCallPayloadThatContainsASecret() {
		DataMinimizationAdvisor advisor = maskingAdvisor();
		CallAdvisorChain chain = mock(CallAdvisorChain.class);
		ToolCallPart toolCall = new ToolCallPart(new AssistantMessage.ToolCall("1", "function", "lookup", "{}"),
				new OpaquePayload("openai", "tool_call_additional_properties", "{\"extra\":\"ada@example.com\"}"),
				Map.of());
		AssistantMessage assistant = AssistantMessage.builder().parts(List.of(toolCall)).build();

		ChatClientResponse response = advisor.adviseCall(
				ChatClientRequest.builder().prompt(new Prompt(List.of(new UserMessage("continue"), assistant))).build(),
				chain);

		assertThat(GuardrailRefusal.isRefusal(response.chatResponse())).isTrue();
		verify(chain, never()).nextCall(any());
	}

	@Test
	void blocksMediaPayloadThatContainsASecret() {
		DataMinimizationAdvisor advisor = maskingAdvisor();
		CallAdvisorChain chain = mock(CallAdvisorChain.class);
		MediaPart media = new MediaPart(
				Media.builder().mimeType(MimeTypeUtils.IMAGE_PNG).data(URI.create("https://ex.com/a.png")).build(),
				new OpaquePayload("google", "thought_signature", "contact ada@example.com"), Map.of());
		AssistantMessage assistant = AssistantMessage.builder().parts(List.of(media)).build();

		ChatClientResponse response = advisor.adviseCall(
				ChatClientRequest.builder().prompt(new Prompt(List.of(new UserMessage("continue"), assistant))).build(),
				chain);

		assertThat(GuardrailRefusal.isRefusal(response.chatResponse())).isTrue();
		verify(chain, never()).nextCall(any());
	}

	@Test
	void masksAMultiLineToolResultEncodedAsAJsonString() {
		DataMinimizationAdvisor advisor = maskingAdvisor();
		CallAdvisorChain chain = mock(CallAdvisorChain.class);
		ToolResponseMessage toolResponse = ToolResponseMessage.builder()
			.responses(List.of(new ToolResponseMessage.ToolResponse("1", "lookup", "\"Ada\\n123-45-6789\"")))
			.build();

		advisor.adviseCall(ChatClientRequest.builder()
			.prompt(new Prompt(List.of(new UserMessage("continue"), toolResponse)))
			.build(), chain);

		ArgumentCaptor<ChatClientRequest> captor = ArgumentCaptor.forClass(ChatClientRequest.class);
		verify(chain).nextCall(captor.capture());
		ToolResponseMessage sanitized = (ToolResponseMessage) captor.getValue().prompt().getInstructions().get(1);
		assertThat(sanitized.getResponses().get(0).responseData()).isEqualTo("\"Ada\\n[REDACTED:ssn_us]\"");
	}

	@Test
	void blocksToolResultPayloadThatContainsASecret() {
		assertToolResultIsBlocked(new ToolResultPart("1", "lookup", List.of(TextPart.of("ok")), false,
				new OpaquePayload("google", "thought_signature", "contact ada@example.com"), Map.of()));
	}

	@Test
	void blocksSignedToolResultWhoseContentContainsASecret() {
		assertToolResultIsBlocked(new ToolResultPart("1", "lookup", List.of(TextPart.of("contact ada@example.com")),
				false, new OpaquePayload("google", "thought_signature", "c2lnbmF0dXJl"), Map.of()));
	}

	private static void assertToolResultIsBlocked(ToolResultPart result) {
		DataMinimizationAdvisor advisor = maskingAdvisor();
		CallAdvisorChain chain = mock(CallAdvisorChain.class);
		ToolResponseMessage toolResponse = ToolResponseMessage.builder().parts(List.of(result)).build();

		ChatClientResponse response = advisor.adviseCall(ChatClientRequest.builder()
			.prompt(new Prompt(List.of(new UserMessage("continue"), toolResponse)))
			.build(), chain);

		assertThat(GuardrailRefusal.isRefusal(response.chatResponse())).isTrue();
		verify(chain, never()).nextCall(any());
	}

	@Test
	void blocksUnknownPartThatContainsASecret() {
		DataMinimizationAdvisor advisor = maskingAdvisor();
		CallAdvisorChain chain = mock(CallAdvisorChain.class);
		UnknownPart unknown = new UnknownPart("anthropic", "citation", "{\"email\":\"ada@example.com\"}", null,
				Map.of());
		UserMessage userMessage = UserMessage.builder().parts(List.of(TextPart.of("see"), unknown)).build();

		ChatClientResponse response = advisor
			.adviseCall(ChatClientRequest.builder().prompt(new Prompt(List.of(userMessage))).build(), chain);

		assertThat(GuardrailRefusal.isRefusal(response.chatResponse())).isTrue();
		verify(chain, never()).nextCall(any());
	}

	@Test
	void redactsReasoningContentMetadata() {
		DataMinimizationAdvisor advisor = maskingAdvisor();
		CallAdvisorChain chain = mock(CallAdvisorChain.class);
		when(chain.nextCall(any())).thenReturn(okResponse());
		AssistantMessage assistant = AssistantMessage.builder()
			.content("done")
			.properties(Map.of("reasoningContent", "contact ada@example.com", "keep", "yes"))
			.build();
		ChatClientRequest request = ChatClientRequest.builder()
			.prompt(new Prompt(List.of(new UserMessage("continue"), assistant)))
			.build();

		advisor.adviseCall(request, chain);

		ArgumentCaptor<ChatClientRequest> captor = ArgumentCaptor.forClass(ChatClientRequest.class);
		verify(chain).nextCall(captor.capture());
		AssistantMessage sanitized = (AssistantMessage) captor.getValue().prompt().getInstructions().get(1);
		assertThat(sanitized.getMetadata()).containsEntry("reasoningContent", "contact [REDACTED:email]")
			.containsEntry("keep", "yes");
	}

	@Test
	void redactsThinkingMetadata() {
		DataMinimizationAdvisor advisor = maskingAdvisor();
		CallAdvisorChain chain = mock(CallAdvisorChain.class);
		when(chain.nextCall(any())).thenReturn(okResponse());
		AssistantMessage assistant = AssistantMessage.builder()
			.content("done")
			.properties(Map.of("thinking", "contact ada@example.com", "thinking_content", "mail bob@example.com"))
			.build();
		ChatClientRequest request = ChatClientRequest.builder()
			.prompt(new Prompt(List.of(new UserMessage("continue"), assistant)))
			.build();

		advisor.adviseCall(request, chain);

		ArgumentCaptor<ChatClientRequest> captor = ArgumentCaptor.forClass(ChatClientRequest.class);
		verify(chain).nextCall(captor.capture());
		AssistantMessage sanitized = (AssistantMessage) captor.getValue().prompt().getInstructions().get(1);
		assertThat(sanitized.getMetadata()).containsEntry("thinking", "contact [REDACTED:email]")
			.containsEntry("thinking_content", "mail [REDACTED:email]");
	}

	@Test
	void keepsNullAssistantMetadata() {
		DataMinimizationAdvisor advisor = maskingAdvisor();
		CallAdvisorChain chain = mock(CallAdvisorChain.class);
		when(chain.nextCall(any())).thenReturn(okResponse());
		Map<String, Object> metadata = new HashMap<>();
		metadata.put("finishReason", null);
		metadata.put("keep", "yes");
		AssistantMessage assistant = AssistantMessage.builder()
			.content("wrote ada@example.com")
			.properties(metadata)
			.build();
		ChatClientRequest request = ChatClientRequest.builder()
			.prompt(new Prompt(List.of(new UserMessage("continue"), assistant)))
			.build();

		advisor.adviseCall(request, chain);

		ArgumentCaptor<ChatClientRequest> captor = ArgumentCaptor.forClass(ChatClientRequest.class);
		verify(chain).nextCall(captor.capture());
		AssistantMessage sanitized = (AssistantMessage) captor.getValue().prompt().getInstructions().get(1);
		assertThat(sanitized.getText()).isEqualTo("wrote [REDACTED:email]");
		assertThat(sanitized.getMetadata()).containsEntry("finishReason", null).containsEntry("keep", "yes");
	}

	@Test
	void sanitizesLegacyAssistantSubclassThatRejectsParts() {
		DataMinimizationAdvisor advisor = maskingAdvisor();
		CallAdvisorChain chain = mock(CallAdvisorChain.class);
		when(chain.nextCall(any())).thenReturn(okResponse());
		LegacyAssistantMessage assistant = new LegacyAssistantMessage("wrote ada@example.com");
		ChatClientRequest request = ChatClientRequest.builder()
			.prompt(new Prompt(List.of(new UserMessage("continue"), assistant)))
			.build();

		advisor.adviseCall(request, chain);

		ArgumentCaptor<ChatClientRequest> captor = ArgumentCaptor.forClass(ChatClientRequest.class);
		verify(chain).nextCall(captor.capture());
		assertThat(captor.getValue().prompt().getInstructions().get(1).getText()).isEqualTo("wrote [REDACTED:email]");
	}

	@Test
	void preservesAssistantMessageSubclass() {
		DataMinimizationAdvisor advisor = maskingAdvisor();
		CallAdvisorChain chain = mock(CallAdvisorChain.class);
		when(chain.nextCall(any())).thenReturn(okResponse());
		MarkedAssistantMessage assistant = MarkedAssistantMessage.builder()
			.content("wrote ada@example.com")
			.marker("keep")
			.build();
		ChatClientRequest request = ChatClientRequest.builder()
			.prompt(new Prompt(List.of(new UserMessage("continue"), assistant)))
			.build();

		advisor.adviseCall(request, chain);

		ArgumentCaptor<ChatClientRequest> captor = ArgumentCaptor.forClass(ChatClientRequest.class);
		verify(chain).nextCall(captor.capture());
		Message sanitized = captor.getValue().prompt().getInstructions().get(1);
		assertThat(sanitized).isInstanceOf(MarkedAssistantMessage.class);
		assertThat(((MarkedAssistantMessage) sanitized).getMarker()).isEqualTo("keep");
		assertThat(sanitized.getText()).isEqualTo("wrote [REDACTED:email]");
	}

	@Test
	void blocksSignedTextThatContainsASecret() {
		DataMinimizationAdvisor advisor = maskingAdvisor();
		CallAdvisorChain chain = mock(CallAdvisorChain.class);
		UserMessage userMessage = UserMessage.builder()
			.parts(List
				.of(new TextPart("contact ada@example.com", new OpaquePayload("google", "signature", "sig"), Map.of())))
			.build();

		ChatClientResponse response = advisor
			.adviseCall(ChatClientRequest.builder().prompt(new Prompt(List.of(userMessage))).build(), chain);

		assertThat(GuardrailRefusal.isRefusal(response.chatResponse())).isTrue();
		verify(chain, never()).nextCall(any());
	}

	@Test
	void blocksUnknownPartPayloadThatContainsASecret() {
		DataMinimizationAdvisor advisor = maskingAdvisor();
		CallAdvisorChain chain = mock(CallAdvisorChain.class);
		UnknownPart unknown = new UnknownPart("openai", "custom", "{}",
				new OpaquePayload("openai", "custom", "contact ada@example.com"), Map.of());
		UserMessage userMessage = UserMessage.builder().parts(List.of(TextPart.of("see"), unknown)).build();

		ChatClientResponse response = advisor
			.adviseCall(ChatClientRequest.builder().prompt(new Prompt(List.of(userMessage))).build(), chain);

		assertThat(GuardrailRefusal.isRefusal(response.chatResponse())).isTrue();
		verify(chain, never()).nextCall(any());
	}

	@Test
	void redactsOpenAiToolCallMetadata() {
		DataMinimizationAdvisor advisor = maskingAdvisor();
		CallAdvisorChain chain = mock(CallAdvisorChain.class);
		when(chain.nextCall(any())).thenReturn(okResponse());
		AssistantMessage assistant = AssistantMessage.builder()
			.content("done")
			.properties(Map.of("openai.tool_calls.additional_properties",
					Map.of("call_1", "{\"extra\":\"ada@example.com\"}")))
			.build();
		ChatClientRequest request = ChatClientRequest.builder()
			.prompt(new Prompt(List.of(new UserMessage("continue"), assistant)))
			.build();

		advisor.adviseCall(request, chain);

		ArgumentCaptor<ChatClientRequest> captor = ArgumentCaptor.forClass(ChatClientRequest.class);
		verify(chain).nextCall(captor.capture());
		AssistantMessage sanitized = (AssistantMessage) captor.getValue().prompt().getInstructions().get(1);
		assertThat(sanitized.getMetadata().get("openai.tool_calls.additional_properties"))
			.isEqualTo(Map.of("call_1", "{\"extra\":\"[REDACTED:email]\"}"));
	}

	@Test
	void blocksEscapedSecretInReasoning() {
		DataMinimizationAdvisor advisor = maskingAdvisor();
		CallAdvisorChain chain = mock(CallAdvisorChain.class);
		AssistantMessage assistant = AssistantMessage.builder()
			.reasoning(ReasoningPart.of("see {\"email\":\"ada\\u0040example.com\"}"))
			.content("done")
			.build();

		ChatClientResponse response = advisor.adviseCall(
				ChatClientRequest.builder().prompt(new Prompt(List.of(new UserMessage("continue"), assistant))).build(),
				chain);

		assertThat(GuardrailRefusal.isRefusal(response.chatResponse())).isTrue();
		verify(chain, never()).nextCall(any());
	}

	@Test
	void keepsRewrittenTextWhenMutateRestoresContent() {
		DataMinimizationAdvisor advisor = maskingAdvisor();
		CallAdvisorChain chain = mock(CallAdvisorChain.class);
		when(chain.nextCall(any())).thenReturn(okResponse());
		ContentRestoringAssistantMessage assistant = ContentRestoringAssistantMessage.builder()
			.content("wrote ada@example.com")
			.build();
		ChatClientRequest request = ChatClientRequest.builder()
			.prompt(new Prompt(List.of(new UserMessage("continue"), assistant)))
			.build();

		advisor.adviseCall(request, chain);

		ArgumentCaptor<ChatClientRequest> captor = ArgumentCaptor.forClass(ChatClientRequest.class);
		verify(chain).nextCall(captor.capture());
		assertThat(captor.getValue().prompt().getInstructions().get(1).getText()).isEqualTo("wrote [REDACTED:email]");
	}

	@Test
	void defaultOrderIsCloseToTheModel() {
		assertThat(maskingAdvisor().getOrder()).isEqualTo(org.springframework.core.Ordered.LOWEST_PRECEDENCE - 1000);
	}

	private static DataMinimizationAdvisor maskingAdvisor() {
		return DataMinimizationAdvisor
			.builder(DataMinimizationPolicy.builder()
				.detector(RegexSensitiveDataDetector.defaults())
				.replacement(ReplacementStyle.MASK)
				.build())
			.build();
	}

	private static DataMinimizationPolicy failClosedPolicy() {
		return DataMinimizationPolicy.builder()
			.detector(RegexSensitiveDataDetector.defaults())
			.failClosed(true)
			.build();
	}

	private static ChatClientRequest requestWithEmail() {
		return ChatClientRequest.builder().prompt(new Prompt(new UserMessage("email me at ada@example.com"))).build();
	}

	private static ChatClientResponse okResponse() {
		return ChatClientResponse.builder()
			.chatResponse(
					ChatResponse.builder().generations(List.of(new Generation(new AssistantMessage("ok")))).build())
			.context(Map.of())
			.build();
	}

	/**
	 * Legacy assistant subclass whose builder rejects explicit parts.
	 */
	static final class LegacyAssistantMessage extends AssistantMessage {

		LegacyAssistantMessage(String content) {
			super(content, Map.of(), List.of(), List.of());
		}

		@Override
		public Builder mutate() {
			return builder().content(getText()).properties(getMetadata());
		}

		public static Builder builder() {
			return new Builder();
		}

		static final class Builder extends AssistantMessage.Builder<Builder> {

			@Override
			public LegacyAssistantMessage build() {
				return new LegacyAssistantMessage(this.content);
			}

		}

	}

	/**
	 * Assistant subclass used to check that sanitizing keeps the runtime type.
	 */
	static final class MarkedAssistantMessage extends AssistantMessage {

		private final String marker;

		private MarkedAssistantMessage(List<MessagePart> parts, Map<String, Object> properties, String marker) {
			super(parts, properties);
			this.marker = marker;
		}

		String getMarker() {
			return this.marker;
		}

		@Override
		public Builder mutate() {
			return builder().parts(getParts()).properties(getMetadata()).marker(this.marker);
		}

		public static Builder builder() {
			return new Builder();
		}

		static final class Builder extends AssistantMessage.Builder<Builder> {

			private String marker = "";

			Builder marker(String marker) {
				this.marker = marker;
				return this;
			}

			@Override
			protected boolean supportsParts() {
				return true;
			}

			@Override
			public MarkedAssistantMessage build() {
				return new MarkedAssistantMessage(buildParts(), this.properties, this.marker);
			}

		}

	}

	/**
	 * Assistant subclass whose {@code mutate()} puts the current text back through
	 * {@code content(String)}.
	 */
	static final class ContentRestoringAssistantMessage extends AssistantMessage {

		private ContentRestoringAssistantMessage(List<MessagePart> parts, Map<String, Object> properties) {
			super(parts, properties);
		}

		@Override
		public Builder mutate() {
			return builder().parts(getParts()).content(getText()).properties(getMetadata());
		}

		public static Builder builder() {
			return new Builder();
		}

		static final class Builder extends AssistantMessage.Builder<Builder> {

			@Override
			protected boolean supportsParts() {
				return true;
			}

			@Override
			public ContentRestoringAssistantMessage build() {
				return new ContentRestoringAssistantMessage(buildParts(), this.properties);
			}

		}

	}

	/**
	 * Assistant subclass whose {@code mutate()} replaces reasoning, like a DeepSeek
	 * override.
	 */
	static final class OverrideAssistantMessage extends AssistantMessage {

		private final String override;

		private OverrideAssistantMessage(List<MessagePart> parts, Map<String, Object> properties, String override) {
			super(parts, properties);
			this.override = override;
		}

		@Override
		public Builder mutate() {
			return builder().parts(List.of(ReasoningPart.of(this.override), TextPart.of(getText())))
				.properties(getMetadata())
				.override(this.override);
		}

		public static Builder builder() {
			return new Builder();
		}

		static final class Builder extends AssistantMessage.Builder<Builder> {

			private String override = "";

			Builder override(String override) {
				this.override = override;
				return this;
			}

			@Override
			protected boolean supportsParts() {
				return true;
			}

			@Override
			public OverrideAssistantMessage build() {
				return new OverrideAssistantMessage(buildParts(), this.properties, this.override);
			}

		}

	}

}
