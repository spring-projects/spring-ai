/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.tool;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.ai.tool.metadata.ToolMetadata;
import org.springframework.ai.tool.resolution.StaticToolCallbackResolver;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

/**
 * {@link DefaultToolCallingManager} pausing on tool calls that need a person's
 * confirmation, and carrying out {@link ToolCallDecisions}.
 *
 * @author Christian Tzolov
 */
class DefaultToolCallingManagerDecisionsTests {

	private final List<String> ran = new ArrayList<>();

	private final ToolCallingManager manager = ToolCallingManager.builder().build();

	@Test
	void callThatNeedsConfirmationPausesTheBatchBeforeAnythingRuns() {
		ChatResponse reply = reply(toolCall("c1", "weather"), toolCall("c2", "book_flight"));

		assertThatThrownBy(() -> this.manager.executeToolCalls(prompt(), reply)).isInstanceOfSatisfying(
				ToolCallConfirmationRequiredException.class,
				ex -> assertThat(ex.getToolCallIds()).containsExactly("c2"));
		assertThat(this.ran).isEmpty();
	}

	@Test
	void callsThatNeedNoConfirmationRun() {
		ToolExecutionResult result = this.manager.executeToolCalls(prompt(), reply(toolCall("c1", "weather")));

		assertThat(this.ran).containsExactly("weather");
		assertThat(responses(result)).containsExactly("c1=\"sunny\"");
	}

	@Test
	void allowedCallRuns() {
		ToolExecutionResult result = this.manager.executeToolCalls(prompt(), reply(toolCall("c1", "book_flight")),
				ToolCallDecisions.of(ToolCallDecision.allow("c1")));

		assertThat(this.ran).containsExactly("book_flight");
		assertThat(responses(result)).containsExactly("c1=\"booked\"");
		// The question, the reply and the results
		assertThat(result.conversationHistory()).hasSize(3);
		assertThat(result.returnDirect()).isFalse();
	}

	@Test
	void deniedCallAnswersWithItsMessageWithoutRunning() {
		ToolExecutionResult result = this.manager.executeToolCalls(prompt(), reply(toolCall("c1", "book_flight")),
				ToolCallDecisions.of(ToolCallDecision.deny("c1", "Too expensive.")));

		assertThat(this.ran).isEmpty();
		assertThat(responses(result)).containsExactly("c1=Too expensive.");
		assertThat(result.returnDirect()).isFalse();
	}

	@Test
	void everyCallOfTheReplyNeedsDecision() {
		ChatResponse reply = reply(toolCall("c1", "book_flight"), toolCall("c2", "weather"));

		// The ungated call too: the policy is not re-evaluated when a batch resumes
		assertThatThrownBy(
				() -> this.manager.executeToolCalls(prompt(), reply, ToolCallDecisions.of(ToolCallDecision.deny("c1"))))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("missing: [c2]");
		assertThat(this.ran).isEmpty();

		ToolExecutionResult result = this.manager.executeToolCalls(prompt(), reply,
				ToolCallDecisions.of(ToolCallDecision.deny("c1"), ToolCallDecision.allow("c2")));
		assertThat(this.ran).containsExactly("weather");
		assertThat(responses(result)).containsExactly("c1=" + ToolCallDecision.DEFAULT_DENY_MESSAGE, "c2=\"sunny\"");
	}

	@Test
	void decisionMustBeAboutCallOfTheReply() {
		assertThatThrownBy(() -> this.manager.executeToolCalls(prompt(), reply(toolCall("c1", "book_flight")),
				ToolCallDecisions.of(ToolCallDecision.allow("other"))))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("'other'");
		assertThat(this.ran).isEmpty();
	}

	@Test
	void allowedCallWhoseToolThePromptDoesNotCarryIsRefused() {
		// The resolver would find the tool by name; a decision does not reach that far
		ToolCallingManager resolving = resolving();
		Prompt withoutTools = new Prompt(List.of(new UserMessage("Book VX205")),
				ToolCallingChatOptions.builder().build());

		assertThatThrownBy(() -> resolving.executeToolCalls(withoutTools, reply(toolCall("c1", "book_flight")),
				ToolCallDecisions.of(ToolCallDecision.allow("c1"))))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("'book_flight'");
		assertThat(this.ran).isEmpty();

		// A denied call runs nothing, so it needs no tool
		ToolExecutionResult result = resolving.executeToolCalls(withoutTools, reply(toolCall("c1", "book_flight")),
				ToolCallDecisions.of(ToolCallDecision.deny("c1")));
		assertThat(responses(result)).containsExactly("c1=" + ToolCallDecision.DEFAULT_DENY_MESSAGE);
	}

	@Test
	void gatedToolFoundThroughTheResolverPausesToo() {
		Prompt withoutTools = new Prompt(List.of(new UserMessage("Book VX205")),
				ToolCallingChatOptions.builder().build());

		assertThatThrownBy(() -> resolving().executeToolCalls(withoutTools, reply(toolCall("c1", "book_flight"))))
			.isInstanceOf(ToolCallConfirmationRequiredException.class);
		assertThat(this.ran).isEmpty();
	}

	@Test
	void returnDirectOnlyWhenEveryCallRanAndAskedForIt() {
		ToolExecutionResult alone = this.manager.executeToolCalls(prompt(), reply(toolCall("c1", "ticket")),
				ToolCallDecisions.of(ToolCallDecision.allow("c1")));
		assertThat(alone.returnDirect()).isTrue();

		ToolExecutionResult mixed = this.manager.executeToolCalls(prompt(),
				reply(toolCall("c1", "ticket"), toolCall("c2", "book_flight")),
				ToolCallDecisions.of(ToolCallDecision.allow("c1"), ToolCallDecision.deny("c2")));
		assertThat(mixed.returnDirect()).isFalse();
		assertThat(this.ran).containsExactly("ticket", "ticket");
	}

	@Test
	void policyOnTheManagerNamesTheToolsToConfirm() {
		ToolCallingManager naming = ToolCallingManager.builder()
			.toolCallConfirmationPolicy(ToolCallConfirmationPolicy.forTools("weather"))
			.build();

		assertThatThrownBy(() -> naming.executeToolCalls(prompt(), reply(toolCall("c1", "weather"))))
			.isInstanceOf(ToolCallConfirmationRequiredException.class);
		assertThat(this.ran).isEmpty();
	}

	@Test
	void decisionsAreAboutDistinctCalls() {
		assertThatThrownBy(() -> ToolCallDecisions.of(ToolCallDecision.allow("c1"), ToolCallDecision.deny("c1")))
			.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void toolCallKeysAreIdsOrPositions() {
		// An id names its call; a missing, shared or position-like id falls back to the
		// call's position
		AssistantMessage message = message(toolCall("c1", "book_flight"), toolCall(null, "weather"),
				toolCall("", "weather"), toolCall("c2", "weather"), toolCall("c2", "weather"),
				toolCall("#9", "weather"));

		assertThat(ToolCallDecisions.toolCallKeys(message)).containsExactly("c1", "#1", "#2", "#3", "#4", "#5");
	}

	@Test
	void callWithoutIdIsDecidedOnByPosition() {
		// Some providers give tool calls no id; the call is named by its position, and
		// the reply stays as the model gave it
		ChatResponse reply = reply(toolCall("c1", "weather"), toolCall(null, "book_flight"));

		ToolCallConfirmationRequiredException paused = (ToolCallConfirmationRequiredException) catchThrowable(
				() -> this.manager.executeToolCalls(prompt(), reply));

		assertThat(paused).isNotNull();
		assertThat(paused.getToolCallIds()).containsExactly("#1");

		ToolExecutionResult result = this.manager.executeToolCalls(prompt(), reply,
				ToolCallDecisions.of(ToolCallDecision.allow("c1"), ToolCallDecision.allow("#1")));
		assertThat(this.ran).containsExactly("weather", "book_flight");
		// The results carry the calls' own ids, as the model gave them
		assertThat(responses(result)).containsExactly("c1=\"sunny\"", "null=\"booked\"");
		assertThat(result.conversationHistory().get(1)).isSameAs(reply.getResult().getOutput());
	}

	@Test
	void callsSharingIdAreDecidedOnByPosition() {
		// One decision would otherwise apply to both calls
		ChatResponse reply = reply(toolCall("c1", "book_flight"), toolCall("c1", "weather"));

		ToolCallConfirmationRequiredException paused = (ToolCallConfirmationRequiredException) catchThrowable(
				() -> this.manager.executeToolCalls(prompt(), reply));

		assertThat(paused).isNotNull();
		assertThat(paused.getToolCallIds()).containsExactly("#0");

		ToolExecutionResult result = this.manager.executeToolCalls(prompt(), reply,
				ToolCallDecisions.of(ToolCallDecision.deny("#0"), ToolCallDecision.allow("#1")));
		assertThat(this.ran).containsExactly("weather");
		assertThat(responses(result)).containsExactly("c1=" + ToolCallDecision.DEFAULT_DENY_MESSAGE, "c1=\"sunny\"");

		// The shared id names no single call
		assertThatThrownBy(() -> this.manager.executeToolCalls(prompt(), reply,
				ToolCallDecisions.of(ToolCallDecision.allow("c1"))))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("No tool call has the key 'c1'");
	}

	@Test
	void promptEndingWithTheReplyHoldsItOnceInTheHistory() {
		// An application that holds the whole conversation passes it as the prompt
		AssistantMessage paused = message(toolCall("c1", "book_flight"));
		UserMessage question = new UserMessage("Book VX205");

		ToolExecutionResult result = this.manager.executeToolCalls(prompt(question, paused), reply(paused),
				ToolCallDecisions.of(ToolCallDecision.allow("c1")));

		assertThat(result.conversationHistory()).hasSize(3);
		assertThat(result.conversationHistory().get(1)).isSameAs(paused);
		assertThat(responses(result)).containsExactly("c1=\"booked\"");
	}

	@Test
	void promptEndingWithTheReplyHoldsItOnceWhenPerToolLimitExceeded() {
		ToolCallingManager limited = ToolCallingManager.builder().maxCallsPerTool("book_flight", 1).build();
		AssistantMessage paused = message(toolCall("c1", "book_flight"), toolCall("c2", "book_flight"));
		UserMessage question = new UserMessage("Book two flights");

		assertThatThrownBy(() -> limited.executeToolCalls(prompt(question, paused), reply(paused),
				ToolCallDecisions.of(ToolCallDecision.allow("c1"), ToolCallDecision.allow("c2"))))
			.isInstanceOfSatisfying(ToolCallLimitExceededException.class, ex -> {
				assertThat(ex.getToolName()).isEqualTo("book_flight");
				assertThat(ex.getLimit()).isEqualTo(1);
				assertThat(this.ran).containsExactly("book_flight");

				List<Message> history = ex.getPartialToolExecutionResult().conversationHistory();
				assertThat(history).hasSize(3);
				assertThat(history.get(0)).isSameAs(question);
				assertThat(history.get(1)).isSameAs(paused);
				ToolResponseMessage responseMessage = (ToolResponseMessage) history.get(2);
				assertThat(responseMessage.getResponses()).hasSize(2);
				assertThat(responseMessage.getResponses().get(0).id()).isEqualTo("c1");
				assertThat(responseMessage.getResponses().get(0).responseData()).isEqualTo("\"booked\"");
				assertThat(responseMessage.getResponses().get(1).id()).isEqualTo("c2");
				assertThat(responseMessage.getResponses().get(1).responseData()).contains("limit");
			});
	}

	@Test
	void promptEndingWithTheReplyHoldsItOnceWhenTotalLimitExceeded() {
		ToolCallingManager limited = ToolCallingManager.builder().maxTotalToolCalls(1).build();
		UserMessage question = new UserMessage("Check weather and book VX205");
		AssistantMessage priorReply = message(toolCall("c1", "weather"));
		ToolResponseMessage priorResponse = ToolResponseMessage.builder()
			.responses(List.of(new ToolResponseMessage.ToolResponse("c1", "weather", "\"sunny\"")))
			.build();
		AssistantMessage paused = message(toolCall("c2", "book_flight"));

		assertThatThrownBy(() -> limited.executeToolCalls(prompt(question, priorReply, priorResponse, paused),
				reply(paused), ToolCallDecisions.of(ToolCallDecision.allow("c2"))))
			.isInstanceOfSatisfying(ToolCallLimitExceededException.class, ex -> {
				assertThat(ex.getToolName()).isNull();
				assertThat(ex.getLimit()).isEqualTo(1);
				assertThat(this.ran).isEmpty();

				List<Message> history = ex.getPartialToolExecutionResult().conversationHistory();
				assertThat(history).hasSize(5);
				assertThat(history.get(0)).isSameAs(question);
				assertThat(history.get(1)).isSameAs(priorReply);
				assertThat(history.get(2)).isSameAs(priorResponse);
				assertThat(history.get(3)).isSameAs(paused);
				ToolResponseMessage responseMessage = (ToolResponseMessage) history.get(4);
				assertThat(responseMessage.getResponses()).singleElement().satisfies(response -> {
					assertThat(response.id()).isEqualTo("c2");
					assertThat(response.responseData()).contains("limit");
				});
			});
	}

	@Test
	void promptWithoutTheReplyIncludesItOnceWhenLimitExceeded() {
		ToolCallingManager limited = ToolCallingManager.builder().maxCallsPerTool("book_flight", 1).build();
		AssistantMessage paused = message(toolCall("c1", "book_flight"), toolCall("c2", "book_flight"));
		UserMessage question = new UserMessage("Book two flights");

		assertThatThrownBy(() -> limited.executeToolCalls(prompt(question), reply(paused),
				ToolCallDecisions.of(ToolCallDecision.allow("c1"), ToolCallDecision.allow("c2"))))
			.isInstanceOfSatisfying(ToolCallLimitExceededException.class, ex -> {
				assertThat(ex.getToolName()).isEqualTo("book_flight");
				assertThat(ex.getLimit()).isEqualTo(1);
				assertThat(this.ran).containsExactly("book_flight");

				List<Message> history = ex.getPartialToolExecutionResult().conversationHistory();
				assertThat(history).hasSize(3);
				assertThat(history.get(0)).isSameAs(question);
				assertThat(history.get(1)).isSameAs(paused);
				ToolResponseMessage responseMessage = (ToolResponseMessage) history.get(2);
				assertThat(responseMessage.getResponses()).hasSize(2);
				assertThat(responseMessage.getResponses().get(0).id()).isEqualTo("c1");
				assertThat(responseMessage.getResponses().get(0).responseData()).isEqualTo("\"booked\"");
				assertThat(responseMessage.getResponses().get(1).id()).isEqualTo("c2");
				assertThat(responseMessage.getResponses().get(1).responseData()).contains("limit");
			});
	}

	@Test
	void denyMessageIsNeverBlank() {
		assertThatThrownBy(() -> ToolCallDecision.deny("c1", " ")).isInstanceOf(IllegalArgumentException.class);
		assertThat(ToolCallDecision.deny("c1").denyMessage()).isEqualTo(ToolCallDecision.DEFAULT_DENY_MESSAGE);
	}

	private ToolCallingManager resolving() {
		return ToolCallingManager.builder()
			.toolCallbackResolver(new StaticToolCallbackResolver(
					List.of(tool("book_flight", "booked", ToolMetadata.builder().requiresConfirmation(true).build()))))
			.resolutionFallbackEnabled(true)
			.build();
	}

	private Prompt prompt() {
		return prompt(new UserMessage("Book VX205"));
	}

	/** A prompt with the messages, carrying the tools. */
	private Prompt prompt(Message... messages) {
		List<ToolCallback> tools = List.of(
				tool("book_flight", "booked", ToolMetadata.builder().requiresConfirmation(true).build()),
				tool("weather", "sunny", ToolMetadata.builder().build()), tool("ticket", "VX205-14C",
						ToolMetadata.builder().requiresConfirmation(true).returnDirect(true).build()));
		return new Prompt(List.of(messages), ToolCallingChatOptions.builder().toolCallbacks(tools).build());
	}

	private ToolCallback tool(String name, String result, ToolMetadata metadata) {
		return FunctionToolCallback.builder(name, (Input input) -> {
			this.ran.add(name);
			return result;
		}).description(name).inputType(Input.class).toolMetadata(metadata).build();
	}

	private static AssistantMessage.ToolCall toolCall(String id, String tool) {
		return new AssistantMessage.ToolCall(id, "function", tool, "{}");
	}

	private static AssistantMessage message(AssistantMessage.ToolCall... toolCalls) {
		return AssistantMessage.builder().content("").toolCalls(List.of(toolCalls)).build();
	}

	private static ChatResponse reply(AssistantMessage message) {
		return new ChatResponse(List.of(new Generation(message)));
	}

	private static ChatResponse reply(AssistantMessage.ToolCall... toolCalls) {
		return reply(message(toolCalls));
	}

	/** "id=data" per tool result the history ends with. */
	private static List<String> responses(ToolExecutionResult result) {
		List<Message> history = result.conversationHistory();
		ToolResponseMessage responses = (ToolResponseMessage) history.get(history.size() - 1);
		return responses.getResponses().stream().map(r -> r.id() + "=" + r.responseData()).toList();
	}

	record Input() {
	}

}
