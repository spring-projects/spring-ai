/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.anthropic;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import com.anthropic.errors.BadRequestException;
import com.anthropic.models.messages.OutputConfig;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.ai.anthropic.chat.MockWeatherService;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.messages.part.MessagePart;
import org.springframework.ai.chat.messages.part.ReasoningPart;
import org.springframework.ai.chat.messages.part.TextPart;
import org.springframework.ai.chat.messages.part.UnknownPart;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.MessageAggregator;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.content.Media;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.util.MimeTypeUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * Thinking that is sent back after the system prompt, the tools or an earlier message
 * changed. Anthropic rejects it, which the tests check with thinking that carries no
 * fingerprint, and {@link ThinkingPrefix} leaves it out of the request.
 *
 * @author Christian Tzolov
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@EnabledIfEnvironmentVariable(named = "ANTHROPIC_API_KEY", matches = ".+")
class AnthropicThinkingPrefixIT {

	private static final String MODEL = "claude-sonnet-5-6";

	private static final String MISMATCH = "The block is bound to a different conversation";

	private static final SystemMessage SYSTEM = new SystemMessage("You solve puzzles. Answer in one short sentence.");

	private static final UserMessage NEXT = new UserMessage("Thanks. Reply with the word OK.");

	private final AnthropicChatModel chatModel = AnthropicChatModel.builder().build();

	/** Three completed turns, every reply with thinking: user, assistant, user, ... */
	private final List<Message> turns = new ArrayList<>();

	@BeforeAll
	void threeTurnsWithThinking() {
		for (String question : List.of(
				"Using each of 3, 3, 8 and 8 exactly once with + - * /, make 24. Give the expression.",
				"Now make 24 from 1, 5, 5 and 5. Give the expression.",
				"Now make 24 from 1, 3, 4 and 6. Give the expression.")) {
			this.turns.add(new UserMessage(question));
			AssistantMessage reply = call(SYSTEM, this.turns, options().build());
			assertThat(reply.getReasoning()).as("the model has to think for this test to mean anything").isNotEmpty();
			this.turns.add(reply);
		}
	}

	@Test
	void unchangedHistoryKeepsItsThinking() {
		assertThat(thinkingSent(SYSTEM, this.turns, options().build())).isEqualTo(3);
		assertAccepted(SYSTEM, this.turns, options().build());
	}

	@Test
	void changedSystemPrompt() {
		assertHandled(new SystemMessage(SYSTEM.getText() + " Be polite."), this.turns, options().build(), 0);
	}

	@Test
	void changedUserMessage() {
		List<Message> history = new ArrayList<>(this.turns);
		history.set(2, new UserMessage(this.turns.get(2).getText() + " Context: none."));
		assertHandled(SYSTEM, history, options().build(), 1);
	}

	@Test
	void droppedFirstTurn() {
		assertHandled(SYSTEM, this.turns.subList(2, 6), options().build(), 0);
	}

	@Test
	void addedTool() {
		assertHandled(SYSTEM, this.turns, options().toolCallbacks(weather()).build(), 0);
	}

	@Test
	void missingMiddleThinking() {
		List<Message> history = new ArrayList<>(this.turns);
		history.set(3, withoutThinking(history.get(3)));
		assertHandled(SYSTEM, history, options().build(), 1);
	}

	@Test
	void missingOldestThinkingKeepsTheRest() {
		List<Message> history = new ArrayList<>(this.turns);
		history.set(1, withoutThinking(history.get(1)));
		assertThat(thinkingSent(SYSTEM, history, options().build())).isEqualTo(2);
		assertAccepted(SYSTEM, history, options().build());
	}

	@Test
	void toolLoopKeepsItsThinking() {
		AnthropicChatOptions options = options().toolCallbacks(weather()).build();
		List<Message> conversation = new ArrayList<>(List.of(SYSTEM, new UserMessage("Make 24 from 3, 3, 8 and 8, each "
				+ "used exactly once, with + - * /. If the expression has a division look up the weather in Paris, "
				+ "else in Rome. Then look up Tokyo, and say which of the two is warmer.")));
		int thinking = 0;
		for (int round = 0; round < 6; round++) {
			Prompt prompt = new Prompt(conversation, options);
			assertThat(thinkingBlocks(prompt)).isEqualTo(thinking);
			ChatResponse response = this.chatModel.call(prompt);
			thinking += response.getResult().getOutput().getReasoning().size();
			if (!response.hasToolCalls()) {
				break;
			}
			conversation = ToolCallingManager.builder()
				.build()
				.executeToolCalls(prompt, response)
				.conversationHistory();
		}
		assertThat(conversation).hasSizeGreaterThan(2);
		assertThat(thinking).isPositive();
	}

	@Test
	void streamedThinkingIsHandled() {
		AssistantMessage reply = stream(SYSTEM, List.of(this.turns.get(0)), options().build());
		assertThat(reply.getReasoning()).isNotEmpty();
		List<Message> history = List.of(this.turns.get(0), reply);

		assertThat(thinkingSent(SYSTEM, history, options().build())).isEqualTo(reply.getReasoning().size());
		assertAccepted(SYSTEM, history, options().build());
		assertHandled(new SystemMessage("Be brief."), history, options().build(), 0);
	}

	/** The format instructions reach the model, and never the memory. */
	@Test
	void turnAfterEntity() {
		ChatMemory memory = MessageWindowChatMemory.builder().build();
		ChatClient client = ChatClient.builder(this.chatModel)
			.defaultOptions(options())
			.defaultAdvisors(MessageChatMemoryAdvisor.builder(memory).build())
			.build();
		client.prompt()
			.user(this.turns.get(0).getText())
			.advisors(advisors -> advisors.param(ChatMemory.CONVERSATION_ID, "c1"))
			.call()
			.entity(Solution.class);
		assertThat(memory.get("c1")).last()
			.satisfies(reply -> assertThat(((AssistantMessage) reply).getReasoning()).isNotEmpty());

		assertThat(client.prompt()
			.user(NEXT.getText())
			.advisors(advisors -> advisors.param(ChatMemory.CONVERSATION_ID, "c1"))
			.call()
			.content()).isNotEmpty();
	}

	@Test
	void toolOrderDoesNotCount() {
		ToolCallback time = FunctionToolCallback.builder("getTime", (String zone) -> "12:00")
			.description("Get the time")
			.inputType(String.class)
			.build();
		AssistantMessage reply = call(SYSTEM, this.turns.subList(0, 1),
				options().toolCallbacks(weather(), time).build());
		assertThat(reply.getReasoning()).isNotEmpty();
		List<Message> history = List.of(this.turns.get(0), reply);
		AnthropicChatOptions reordered = options().toolCallbacks(time, weather()).build();

		assertThat(thinkingSent(SYSTEM, history, reordered)).isEqualTo(reply.getReasoning().size());
		assertAccepted(SYSTEM, history, reordered);
	}

	@ParameterizedTest
	@ValueSource(booleans = { false, true })
	void changeInsideAReply(boolean streaming) {
		UserMessage question = new UserMessage("Do this strictly in order. First search the web for the height of the "
				+ "Eiffel Tower and tell me in one sentence. Only then search for the height of Tokyo Tower and tell me "
				+ "in one sentence. Then work out carefully how many of each, stacked, fit in 8849 m.");
		AnthropicChatOptions options = options().webSearchTool(AnthropicWebSearchTool.builder().maxUses(4).build())
			.build();
		AssistantMessage reply = streaming ? stream(SYSTEM, List.of(question), options)
				: call(SYSTEM, List.of(question), options);
		List<MessagePart> parts = reply.getParts();
		int last = parts.lastIndexOf(reply.getReasoning().get(reply.getReasoning().size() - 1));
		assertThat(parts.subList(0, last)).as("the model has to search before it thinks")
			.anyMatch(UnknownPart.class::isInstance);

		assertThat(thinkingSent(SYSTEM, List.of(question, reply), options)).isEqualTo(reply.getReasoning().size());
		assertAccepted(SYSTEM, List.of(question, reply), options);

		// A text added right before the last thinking
		List<MessagePart> changed = new ArrayList<>(parts);
		int first = last;
		while (changed.get(first - 1) instanceof ReasoningPart) {
			first--;
		}
		changed.add(first, TextPart.of("Added."));
		long before = parts.subList(0, first).stream().filter(ReasoningPart.class::isInstance).count();
		assertHandled(SYSTEM, List.of(question, AssistantMessage.builder().parts(changed).build()), options,
				(int) before);
	}

	@Test
	void queryOfAnImageUrlDoesNotCount() {
		AssistantMessage reply = call(SYSTEM, List.of(imageQuestion("?v=1")), options().build());
		assertThat(reply.getReasoning()).isNotEmpty();
		List<Message> history = List.of(imageQuestion("?v=2"), reply);

		assertThat(thinkingSent(SYSTEM, history, options().build())).isEqualTo(reply.getReasoning().size());
		assertAccepted(SYSTEM, history, options().build());
	}

	private static UserMessage imageQuestion(String query) {
		return UserMessage.builder()
			.text("Count the fruits by kind, then work out how many ways there are to put them all in a row.")
			.media(new Media(MimeTypeUtils.IMAGE_PNG,
					URI.create("https://docs.spring.io/spring-ai/reference/_images/multimodal.test.png" + query)))
			.build();
	}

	private AssistantMessage stream(SystemMessage system, List<Message> conversation, AnthropicChatOptions options) {
		List<Message> messages = new ArrayList<>(List.of(system));
		messages.addAll(conversation);
		AtomicReference<ChatResponse> response = new AtomicReference<>();
		new MessageAggregator().aggregate(this.chatModel.stream(new Prompt(messages, options)), response::set)
			.blockLast();
		return response.get().getResult().getOutput();
	}

	private void assertAccepted(SystemMessage system, List<Message> history, AnthropicChatOptions options) {
		assertThat(call(system, withNext(history), options)).isNotNull();
	}

	/**
	 * Anthropic rejects the thinking, and with fingerprints the request goes through with
	 * the expected number of thinking blocks.
	 */
	private void assertHandled(SystemMessage system, List<Message> history, AnthropicChatOptions options,
			int expectedThinking) {
		List<Message> plain = history.stream().map(AnthropicThinkingPrefixIT::withoutFingerprint).toList();
		assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> call(system, withNext(plain), options))
			.withMessageContaining(MISMATCH);
		assertThat(thinkingSent(system, history, options)).isEqualTo(expectedThinking);
		assertAccepted(system, history, options);
	}

	private long thinkingSent(SystemMessage system, List<Message> history, AnthropicChatOptions options) {
		List<Message> messages = new ArrayList<>(List.of(system));
		messages.addAll(withNext(history));
		return thinkingBlocks(new Prompt(messages, options));
	}

	private long thinkingBlocks(Prompt prompt) {
		return this.chatModel.createRequest(prompt, false)
			.messages()
			.stream()
			.filter(message -> message.content().isContentBlockParams())
			.flatMap(message -> message.content().asContentBlockParams().stream())
			.filter(block -> block.isThinking() || block.isRedactedThinking())
			.count();
	}

	private AssistantMessage call(SystemMessage system, List<Message> conversation, AnthropicChatOptions options) {
		List<Message> messages = new ArrayList<>();
		messages.add(system);
		messages.addAll(conversation);
		return this.chatModel.call(new Prompt(messages, options)).getResult().getOutput();
	}

	private static List<Message> withNext(List<Message> history) {
		List<Message> messages = new ArrayList<>(history);
		messages.add(NEXT);
		return messages;
	}

	private static Message withoutThinking(Message message) {
		if (!(message instanceof AssistantMessage assistant)) {
			return message;
		}
		return AssistantMessage.builder()
			.parts(assistant.getParts().stream().filter(part -> !(part instanceof ReasoningPart)).toList())
			.build();
	}

	/** As a version before 2.1.2 stored it: sent back whatever changed. */
	private static Message withoutFingerprint(Message message) {
		if (!(message instanceof AssistantMessage assistant)) {
			return message;
		}
		return AssistantMessage.builder()
			.parts(assistant.getParts()
				.stream()
				.map(part -> (part instanceof ReasoningPart) ? part.withAttributes(Map.of()) : part)
				.toList())
			.build();
	}

	private static ToolCallback weather() {
		return FunctionToolCallback.builder("getCurrentWeather", new MockWeatherService())
			.description("Get the weather in a location")
			.inputType(MockWeatherService.Request.class)
			.build();
	}

	private static AnthropicChatOptions.Builder options() {
		return AnthropicChatOptions.builder()
			.model(MODEL)
			.maxTokens(16000)
			.thinkingAdaptive()
			.effort(OutputConfig.Effort.HIGH);
	}

	record Solution(String expression) {
	}

}
