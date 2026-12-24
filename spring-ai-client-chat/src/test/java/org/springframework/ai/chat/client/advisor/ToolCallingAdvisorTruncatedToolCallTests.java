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

package org.springframework.ai.chat.client.advisor;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.AssistantMessage.ToolCall;
import org.springframework.ai.chat.metadata.ChatGenerationMetadata;
import org.springframework.ai.chat.metadata.FinishReasonCategory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.tool.annotation.Tool;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@link ToolCallingAdvisor} with responses cut off by a token limit.
 *
 * @author Musab Zafar
 */
class ToolCallingAdvisorTruncatedToolCallTests {

	private final List<String> invocations = new ArrayList<>();

	@Tool(description = "Delete all files under a directory")
	public String purge(String path) {
		this.invocations.add("purge(" + path + ")");
		return "purged " + path;
	}

	@Test
	void callDoesNotRunToolCallsOfATruncatedResponse() {
		ChatResponse response = chatClient(truncatedToolCall("length"), text("done")).prompt("clean up")
			.call()
			.chatResponse();

		assertThat(this.invocations).isEmpty();
		assertThat(response).isNotNull();
		assertThat(response.hasToolCalls()).isTrue();
		assertThat(response.hasFinishReasonCategory(FinishReasonCategory.TRUNCATED)).isTrue();
	}

	@Test
	void callDoesNotRunToolCallsWhenOnlyTheLastOfSeveralIsCut() {
		AssistantMessage message = AssistantMessage.builder()
			.toolCalls(List.of(new ToolCall("call_1", "function", "purge", "{\"path\":\"/tmp\"}"),
					new ToolCall("call_2", "function", "purge", "")))
			.build();

		chatClient(reply(message, "max_tokens"), text("done")).prompt("clean up").call().chatResponse();

		assertThat(this.invocations).isEmpty();
	}

	@Test
	void callRunsToolCallsOfACompleteResponse() {
		AssistantMessage message = AssistantMessage.builder()
			.toolCalls(List.of(new ToolCall("call_1", "function", "purge", "{\"path\":\"/tmp\"}")))
			.build();

		String content = chatClient(reply(message, "tool_calls"), text("done")).prompt("clean up").call().content();

		assertThat(this.invocations).containsExactly("purge(/tmp)");
		assertThat(content).isEqualTo("done");
	}

	@Test
	void streamDoesNotRunToolCallsOfATruncatedResponse() {
		List<ChatResponse> responses = chatClient(truncatedToolCall("MAX_TOKENS"), text("done")).prompt("clean up")
			.stream()
			.chatResponse()
			.collectList()
			.block();

		assertThat(this.invocations).isEmpty();
		assertThat(responses).isNotEmpty();
		assertThat(responses)
			.noneMatch(r -> r.getResult() != null && "done".equals(r.getResult().getOutput().getText()));
	}

	@Test
	void streamReturnsToolCallsCutOffInALaterChunk() {
		List<ChatResponse> responses = streamingChatClient(
				List.of(reply(purgeCall(""), null), reply(new AssistantMessage(""), "length")), List.of(text("done")))
			.prompt("clean up")
			.stream()
			.chatResponse()
			.collectList()
			.block();

		assertThat(this.invocations).isEmpty();
		assertThat(responses).filteredOn(ChatResponse::hasToolCalls)
			.singleElement()
			.satisfies(r -> assertThat(r.hasFinishReasonCategory(FinishReasonCategory.TRUNCATED)).isTrue());
		assertThat(responses)
			.noneMatch(r -> r.getResult() != null && "done".equals(r.getResult().getOutput().getText()));
	}

	@Test
	void streamRunsToolCallsCompletedInALaterChunk() {
		List<ChatResponse> responses = streamingChatClient(
				List.of(reply(purgeCall("{\"path\":\"/tmp\"}"), null), reply(new AssistantMessage(""), "tool_calls")),
				List.of(text("done")))
			.prompt("clean up")
			.stream()
			.chatResponse()
			.collectList()
			.block();

		assertThat(this.invocations).containsExactly("purge(/tmp)");
		assertThat(responses).noneMatch(ChatResponse::hasToolCalls);
	}

	@Test
	void defaultCheckerRejectsTruncatedToolCallsAndAcceptsOthers() {
		var checker = ToolCallingAdvisor.DEFAULT_TOOL_EXECUTION_ELIGIBILITY_CHECKER;

		assertThat(checker.isToolCallResponse(truncatedToolCall("length"))).isFalse();
		assertThat(checker.isToolCallResponse(truncatedToolCall("max_tokens"))).isFalse();
		assertThat(checker.isToolCallResponse(truncatedToolCall("tool_calls"))).isTrue();
		assertThat(checker.isToolCallResponse(truncatedToolCall(null))).isTrue();
		assertThat(checker.isToolCallResponse(text("done"))).isFalse();
	}

	private ChatClient chatClient(ChatResponse... replies) {
		return ChatClient.builder(new ScriptedChatModel(Stream.of(replies).map(List::of).toList()))
			.defaultTools(this)
			.build();
	}

	@SafeVarargs
	private ChatClient streamingChatClient(List<ChatResponse>... rounds) {
		return ChatClient.builder(new ScriptedChatModel(List.of(rounds))).defaultTools(this).build();
	}

	private static AssistantMessage purgeCall(String arguments) {
		return AssistantMessage.builder()
			.toolCalls(List.of(new ToolCall("call_1", "function", "purge", arguments)))
			.build();
	}

	private static ChatResponse truncatedToolCall(@Nullable String finishReason) {
		return reply(purgeCall(""), finishReason);
	}

	private static ChatResponse text(String text) {
		return reply(new AssistantMessage(text), "stop");
	}

	private static ChatResponse reply(AssistantMessage message, @Nullable String finishReason) {
		return new ChatResponse(
				List.of(new Generation(message, ChatGenerationMetadata.builder().finishReason(finishReason).build())));
	}

	private static final class ScriptedChatModel implements ChatModel {

		private final Iterator<List<ChatResponse>> rounds;

		ScriptedChatModel(List<List<ChatResponse>> rounds) {
			this.rounds = rounds.iterator();
		}

		@Override
		public ChatResponse call(Prompt prompt) {
			return this.rounds.next().get(0);
		}

		@Override
		public Flux<ChatResponse> stream(Prompt prompt) {
			return Flux.fromIterable(this.rounds.next());
		}

		@Override
		public ChatOptions getOptions() {
			return ToolCallingChatOptions.builder().build();
		}

	}

}
