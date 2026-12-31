/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.session.advisor;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;

import io.micrometer.context.ContextRegistry;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallDecisions;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.session.CreateSessionRequest;
import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.InMemorySessionRepository;
import org.springframework.ai.session.Session;
import org.springframework.ai.session.SessionAttributes;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.compaction.CompactionContext;
import org.springframework.ai.session.compaction.CompactionListener;
import org.springframework.ai.session.compaction.CompactionRequest;
import org.springframework.ai.session.compaction.CompactionResult;
import org.springframework.ai.session.compaction.CompactionStrategy;
import org.springframework.ai.session.compaction.WindowCompactionStrategy;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.ai.tool.metadata.ToolMetadata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;

/**
 * {@link SessionTurnAdvisor} around a real {@link ToolCallingAdvisor} loop and the
 * {@link SessionMemoryAdvisor}, driven through a {@link ChatClient} with a scripted
 * model: one turn per call, however the loop ends.
 *
 * @author Christian Tzolov
 */
class SessionTurnAdvisorTests {

	private final ScriptedChatModel model = new ScriptedChatModel();

	private final SessionService sessionService = DefaultSessionService.builder()
		.sessionRepository(InMemorySessionRepository.builder().build())
		.build();

	private final String sessionId = "s1";

	private final List<String> ran = new CopyOnWriteArrayList<>();

	@Test
	void callRecordsItsMessagesInLog() {
		this.model.thenAnswer("Hi!");

		say(client(), "Hello");

		assertThat(this.sessionService.getActiveMessages(this.sessionId)).extracting(m -> m.getText())
			.containsExactly("Hello", "Hi!");
	}

	@Test
	void returnDirectToolEndsCall() {
		this.model.thenCall("c1", "Lisbon").thenAnswer("Hello again.");
		ToolCallback direct = FunctionToolCallback.builder("get_weather", (City city) -> "Sunny in " + city.city())
			.description("The weather in a city")
			.inputType(City.class)
			.toolMetadata(ToolMetadata.builder().returnDirect(true).build())
			.build();
		ChatClient client = client(direct, ToolCallingAdvisor.builder().build());

		assertThat(say(client, "Weather in Lisbon?")).contains("Sunny in Lisbon");

		// The next call starts its own turn
		assertThat(say(client, "Hi")).isEqualTo("Hello again.");
	}

	@Test
	void returnDirectResultsAreStoredAfterTheirCalls() {
		ChatClient client = looped(tool("get_weather", "Sunny in ", ToolMetadata.builder().returnDirect(true).build()),
				tool("get_time", "Noon in ", ToolMetadata.builder().returnDirect(true).build()));
		this.model.then(prompt -> calls(call("c1", "get_weather", "Paris"), call("c2", "get_time", "Paris")))
			.thenAnswer("You are welcome.");

		say(client, "Weather and time in Paris?");

		assertThat(toolResults(new Prompt(this.sessionService.getActiveMessages(this.sessionId))))
			.containsExactly("\"Sunny in Paris\"", "\"Noon in Paris\"");
		// The next turn's model sees what ran, and the history is valid as stored
		assertThat(say(client, "Thanks", "You are welcome.")).isEqualTo("You are welcome.");
		assertThat(ScriptedChatModel.describe(this.model.prompts().get(1)))
			.containsExactly("Weather and time in Paris?", "call:c1", "result:c1", "Thanks");
	}

	@Test
	void streamedReturnDirectResultIsStoredAfterItsCall() {
		ChatClient client = looped(tool("get_weather", "Sunny in ", ToolMetadata.builder().returnDirect(true).build()));
		this.model.thenCall("c1", "Paris");

		client.prompt()
			.user("Weather in Paris?")
			.advisors(SessionAdvisors.session(this.sessionId))
			.stream()
			.content()
			.blockLast();

		assertThat(ScriptedChatModel.describe(new Prompt(this.sessionService.getActiveMessages(this.sessionId))))
			.containsExactly("Weather in Paris?", "call:c1", "result:c1");
	}

	@Test
	void breachedLimitAnswersEveryCallOfBatch() {
		ToolCallingManager limited = ToolCallingManager.builder().maxTotalToolCalls(1).build();
		ChatClient client = ChatClient.builder(this.model)
			.defaultAdvisors(SessionTurnAdvisor.builder(this.sessionService).build(),
					ToolCallingAdvisor.builder().toolCallingManager(limited).build(),
					SessionMemoryAdvisor.builder(this.sessionService).build())
			.defaultTools(tool("get_weather", "Sunny in ", ToolMetadata.builder().build()))
			.build();
		this.model.then(prompt -> calls(call("c1", "get_weather", "Paris"), call("c2", "get_weather", "Rome"),
				call("c3", "get_weather", "Oslo")));

		say(client, "Weather in Paris, Rome and Oslo?");

		// The first call ran, the second broke the limit, the third never ran
		assertThat(this.ran).containsExactly("get_weather");
		List<String> results = toolResults(new Prompt(this.sessionService.getActiveMessages(this.sessionId)));
		assertThat(results).hasSize(3);
		assertThat(results.get(0)).isEqualTo("\"Sunny in Paris\"");
		assertThat(results.get(1)).isNotBlank().isNotEqualTo(SessionTurnAdvisor.NOT_RUN_TOOL_RESULT);
		assertThat(results.get(2)).isEqualTo(SessionTurnAdvisor.NOT_RUN_TOOL_RESULT);
	}

	@Test
	void breachedToolCallLimitEndsCall() {
		this.model.thenCall("c1", "Lisbon").thenCall("c2", "Porto").thenAnswer("Hello again.");
		ToolCallingAdvisor limited = ToolCallingAdvisor.builder()
			.toolCallingManager(ToolCallingManager.builder().maxTotalToolCalls(1).build())
			.build();
		ChatClient client = client(weather(), limited);

		say(client, "Weather in Lisbon and Porto?");

		assertThat(this.model.prompts()).hasSize(2);
		assertThat(say(client, "Hi")).isEqualTo("Hello again.");
	}

	@Test
	void streamedCallRecordsItsMessages() {
		this.model.thenAnswer("Hi!");

		List<ChatResponse> chunks = client().prompt()
			.user("Hello")
			.advisors(a -> a.param(SessionMemoryAdvisor.SESSION_ID_CONTEXT_KEY, this.sessionId))
			.stream()
			.chatResponse()
			.collectList()
			.block();

		assertThat(chunks).isNotEmpty();
		assertThat(this.sessionService.getActiveMessages(this.sessionId)).hasSize(2);
	}

	@Test
	void compactionRunsOnceTurnHasEnded() {
		AtomicInteger triggered = new AtomicInteger();
		SessionTurnAdvisor turn = SessionTurnAdvisor.builder(this.sessionService)
			.compactionTrigger(request -> triggered.incrementAndGet() > 0)
			.compactionStrategy(WindowCompactionStrategy.builder().lastEvents(2).build())
			.build();
		ChatClient client = client(weather(), turn, ToolCallingAdvisor.builder().build());
		say(client, "Hello", "Hi!");
		this.model.thenCall("c1", "Lisbon").thenAnswer("Sunny.");

		say(client, "Weather in Lisbon?");

		// Once per turn, not once per round of the tool loop
		assertThat(triggered).hasValue(2);
		// The window keeps the newest turn whole: the first one is compacted away
		assertThat(ScriptedChatModel.describe(new Prompt(this.sessionService.getActiveMessages(this.sessionId))))
			.containsExactly("Weather in Lisbon?", "call:c1", "result:c1", "Sunny.");
	}

	@Test
	void failedCompactionDoesNotFailCall() {
		CompactionListener listener = Mockito.mock(CompactionListener.class);
		Mockito.doThrow(new IllegalStateException()).when(listener).onCompactionFailed(Mockito.any(), Mockito.any());
		RuntimeException failure = new IllegalStateException("summarizer unavailable");
		SessionTurnAdvisor turn = SessionTurnAdvisor.builder(this.sessionService)
			.compactionTrigger(request -> true)
			.compactionStrategy(request -> {
				throw failure;
			})
			.compactionListener(listener)
			.build();

		assertThat(say(client(weather(), turn, ToolCallingAdvisor.builder().build()), "Hello", "Hi!")).isEqualTo("Hi!");
		assertThat(this.sessionService.getActiveMessages(this.sessionId)).hasSize(2);
		CompactionContext context = new CompactionContext(this.sessionId, 1, false);
		Mockito.verify(listener).onCompactionStarted(context);
		Mockito.verify(listener).onCompactionFailed(context, failure);
		Mockito.verifyNoMoreInteractions(listener);
	}

	@Test
	void failedBoundaryWriteReportsFailureInsteadOfTheStrategyResult() {
		InMemorySessionRepository repository = Mockito.spy(InMemorySessionRepository.builder().build());
		SessionService service = DefaultSessionService.builder().sessionRepository(repository).build();
		RuntimeException failure = new IllegalStateException("boundary write failed");
		Mockito.doThrow(failure).when(repository).appendEvents(anyString(), anyList(), anyLong());
		CompactionListener listener = Mockito.mock(CompactionListener.class);
		CompactionStrategy window = WindowCompactionStrategy.builder().lastTurns(1).build();
		ChatClient client = ChatClient.builder(this.model)
			.defaultAdvisors(SessionAdvisors.builder(service)
				.compaction(request -> request.currentTurnCount() >= 2, window)
				.compactionListener(listener)
				.build())
			.build();

		say(client, "Hello", "Hi!");
		assertThat(say(client, "How are you?", "Fine.")).isEqualTo("Fine.");

		CompactionContext context = new CompactionContext(this.sessionId, 2, false);
		Mockito.verify(listener).onCompactionStarted(context);
		Mockito.verify(listener).onCompactionFailed(context, failure);
		Mockito.verifyNoMoreInteractions(listener);
		assertThat(service.getActiveMessages(this.sessionId)).hasSize(4);
	}

	@Test
	void competingCompactionFinishesWithAnUnchangedResult() {
		CompactionListener listener = Mockito.mock(CompactionListener.class);
		CompactionStrategy window = WindowCompactionStrategy.builder().lastTurns(1).build();
		SessionTurnAdvisor turn = SessionTurnAdvisor.builder(this.sessionService)
			.compactionTrigger(request -> request.currentTurnCount() >= 2)
			.compactionStrategy(request -> {
				CompactionResult result = window.compact(request);
				// Another compaction records its boundary before this one can write.
				this.sessionService.compact(this.sessionId, other -> true, window);
				return result;
			})
			.compactionListener(listener)
			.build();
		ChatClient client = client(weather(), turn, ToolCallingAdvisor.builder().build());

		say(client, "Hello", "Hi!");
		say(client, "How are you?", "Fine.");

		CompactionContext context = new CompactionContext(this.sessionId, 2, false);
		Mockito.verify(listener).onCompactionStarted(context);
		Mockito.verify(listener).onCompactionFinished(context, CompactionResult.unchanged());
		Mockito.verifyNoMoreInteractions(listener);
		assertThat(this.sessionService.getActiveMessages(this.sessionId)).hasSize(2);
	}

	@Test
	void listenerFailuresDoNotChangeCompactionOrTheReply() {
		CompactionListener listener = Mockito.mock(CompactionListener.class);
		Mockito.doThrow(new IllegalStateException()).when(listener).onCompactionStarted(Mockito.any());
		Mockito.doThrow(new IllegalStateException()).when(listener).onCompactionFinished(Mockito.any(), Mockito.any());
		SessionTurnAdvisor turn = SessionTurnAdvisor.builder(this.sessionService)
			.compactionTrigger(request -> request.currentTurnCount() >= 2)
			.compactionStrategy(WindowCompactionStrategy.builder().lastTurns(1).build())
			.compactionListener(listener)
			.build();
		ChatClient client = client(weather(), turn, ToolCallingAdvisor.builder().build());

		say(client, "Hello", "Hi!");
		assertThat(say(client, "How are you?", "Fine.")).isEqualTo("Fine.");

		assertThat(this.sessionService.getActiveMessages(this.sessionId)).hasSize(2);
		CompactionContext context = new CompactionContext(this.sessionId, 2, false);
		Mockito.verify(listener).onCompactionStarted(context);
		Mockito.verify(listener).onCompactionFinished(Mockito.eq(context), Mockito.any());
		Mockito.verifyNoMoreInteractions(listener);
	}

	@Test
	void asyncCompactionRunsAfterCallReturns() throws Exception {
		HeldCompaction held = new HeldCompaction();
		SessionTurnAdvisor turn = SessionTurnAdvisor.builder(this.sessionService)
			.compactionTrigger(request -> true)
			.compactionStrategy(held)
			.asyncCompaction(true)
			.build();
		ChatClient client = client(weather(), turn, ToolCallingAdvisor.builder().build());

		// The reply comes back while the compaction is still held
		assertThat(say(client, "Hello", "Hi!")).isEqualTo("Hi!");
		assertThat(held.started.await(5, TimeUnit.SECONDS)).isTrue();
		assertThat(turn.isCompacting(this.sessionId)).isTrue();
		held.release.countDown();
		await(() -> !turn.isCompacting(this.sessionId));

		// The next turn's compaction keeps it, the newest turn
		say(client, "Still there?", "Yes.");
		await(() -> ScriptedChatModel.describe(new Prompt(this.sessionService.getActiveMessages(this.sessionId)))
			.equals(List.of("Still there?", "Yes.")));
	}

	@Test
	void asyncCompactionThatNewTurnOvertakesKeepsThatTurnInView() throws Exception {
		CompactionListener listener = Mockito.mock(CompactionListener.class);
		CompactionContext context = new CompactionContext(this.sessionId, 2, true);
		this.sessionService.create(CreateSessionRequest.builder().id(this.sessionId).build());
		this.sessionService.appendMessage(this.sessionId, new UserMessage("Earlier question"));
		this.sessionService.appendMessage(this.sessionId, new AssistantMessage("Earlier answer"));
		HeldCompaction held = new HeldCompaction();
		SessionTurnAdvisor turn = SessionTurnAdvisor.builder(this.sessionService)
			.compactionTrigger(request -> true)
			.compactionStrategy(held)
			.compactionListener(listener)
			.asyncCompaction(true)
			.build();
		ChatClient client = client(weather(), turn, ToolCallingAdvisor.builder().build());
		say(client, "Hello", "Hi!");
		try {
			assertThat(held.started.await(5, TimeUnit.SECONDS)).isTrue();
			Mockito.verify(listener).onCompactionStarted(context);
			Mockito.verifyNoMoreInteractions(listener);

			// The running compaction must preserve the turn written after it started.
			say(client, "Still there?", "Yes.");
		}
		finally {
			held.release.countDown();
		}
		await(() -> !turn.isCompacting(this.sessionId));
		assertThat(held.calls).hasValue(1);
		ArgumentCaptor<CompactionResult> result = ArgumentCaptor.forClass(CompactionResult.class);
		Mockito.verify(listener).onCompactionFinished(Mockito.eq(context), result.capture());
		Mockito.verifyNoMoreInteractions(listener);
		assertThat(result.getValue().preservedEvents()).hasSize(4);
		assertThat(ScriptedChatModel.describe(new Prompt(this.sessionService.getActiveMessages(this.sessionId))))
			.containsExactly("Hello", "Hi!", "Still there?", "Yes.");

		// The next turn's compaction lands
		say(client, "Bye", "Bye!");
		await(() -> ScriptedChatModel.describe(new Prompt(this.sessionService.getActiveMessages(this.sessionId)))
			.equals(List.of("Bye", "Bye!")));
		assertThat(held.calls).hasValue(2);
	}

	@Test
	void asyncCompactionRunsWithCallersContext() throws Exception {
		// Stands in for Spring Security's SecurityContext, which registers the same way
		ThreadLocal<String> caller = new ThreadLocal<>();
		ContextRegistry.getInstance()
			.registerThreadLocalAccessor("test.caller", caller::get, caller::set, caller::remove);
		AtomicReference<String> seen = new AtomicReference<>();
		CountDownLatch compacted = new CountDownLatch(1);
		CompactionStrategy recording = request -> {
			seen.set(caller.get());
			compacted.countDown();
			return CompactionResult.unchanged();
		};
		ChatClient client = client(weather(),
				SessionTurnAdvisor.builder(this.sessionService)
					.compactionTrigger(request -> true)
					.compactionStrategy(recording)
					.asyncCompaction(true)
					.build(),
				ToolCallingAdvisor.builder().build());
		try {
			caller.set("alice");
			say(client, "Hello", "Hi!");

			assertThat(compacted.await(5, TimeUnit.SECONDS)).isTrue();
			assertThat(seen).hasValue("alice");
		}
		finally {
			caller.remove();
			ContextRegistry.getInstance().removeThreadLocalAccessor("test.caller");
		}
	}

	@Test
	void compactionOptionsAreSetTogether() {
		assertThatThrownBy(() -> SessionTurnAdvisor.builder(this.sessionService)
			.compactionStrategy(WindowCompactionStrategy.builder().build())
			.build()).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void chatClientDefaultMetadataLabelsSessionsTurnAdvisorCreates() {
		ChatClient client = ChatClient.builder(this.model)
			.defaultAdvisors(SessionTurnAdvisor.builder(this.sessionService).build(),
					SessionMemoryAdvisor.builder(this.sessionService).build())
			.defaultAdvisors(a -> a.param(SessionMemoryAdvisor.SESSION_METADATA_CONTEXT_KEY,
					Map.of(SessionAttributes.AGENT_NAME, "support", SessionAttributes.AGENT_VERSION, "2")))
			.build();

		say(client, "Hello", "Hi!");

		assertThat(SessionAttributes.agentName(session())).isEqualTo("support");
		assertThat(SessionAttributes.agentVersion(session())).isEqualTo("2");
	}

	// --- Tool calls an earlier turn left open ---

	@Test
	void newMessageAfterUnconfirmedCallAnswersCallInLog() {
		ChatClient client = looped(gatedWeather());
		this.model.thenCall("c1", "Paris");

		ChatResponse paused = client.prompt()
			.user("Weather in Paris?")
			.advisors(SessionAdvisors.session(this.sessionId))
			.call()
			.chatResponse();
		assertThat(ToolCallDecisions.isAwaitingDecision(paused)).isTrue();

		// The user moves on instead of deciding
		assertThat(say(client, "Never mind", "Fine.")).isEqualTo("Fine.");

		assertThat(this.ran).isEmpty();
		Prompt log = new Prompt(this.sessionService.getActiveMessages(this.sessionId));
		assertThat(ScriptedChatModel.describe(log)).containsExactly("Weather in Paris?", "call:c1", "result:c1",
				"Never mind", "Fine.");
		assertThat(toolResults(log)).containsExactly(SessionTurnAdvisor.UNANSWERED_TOOL_RESULT);
		// The model sees the call with its result: nothing was dropped from the prompt
		assertThat(ScriptedChatModel.describe(this.model.prompts().get(1))).containsExactly("Weather in Paris?",
				"call:c1", "result:c1", "Never mind");
	}

	@Test
	void streamedMessageAfterUnconfirmedCallAnswersCallInLog() {
		ChatClient client = looped(gatedWeather());
		this.model.thenCall("c1", "Paris").thenAnswer("Fine.");
		client.prompt().user("Weather in Paris?").advisors(SessionAdvisors.session(this.sessionId)).call().content();

		client.prompt()
			.user("Never mind")
			.advisors(SessionAdvisors.session(this.sessionId))
			.stream()
			.content()
			.blockLast();

		assertThat(ScriptedChatModel.describe(new Prompt(this.sessionService.getActiveMessages(this.sessionId))))
			.containsExactly("Weather in Paris?", "call:c1", "result:c1", "Never mind", "Fine.");
		assertThat(ScriptedChatModel.describe(this.model.prompts().get(1))).containsExactly("Weather in Paris?",
				"call:c1", "result:c1", "Never mind");
	}

	@Test
	void resumedConfirmationKeepsItsOwnResults() {
		ChatClient client = looped(gatedWeather());
		this.model.thenCall("c1", "Paris").thenAnswer("It is sunny.");
		ChatResponse paused = client.prompt()
			.user("Weather in Paris?")
			.advisors(SessionAdvisors.session(this.sessionId))
			.call()
			.chatResponse();

		// The application ran the allowed call and sends the conversation with its result
		ToolResponseMessage results = ToolResponseMessage.builder()
			.responses(List.of(new ToolResponseMessage.ToolResponse("c1", "get_weather", "Sunny in Paris")))
			.build();
		String reply = client.prompt()
			.messages(new UserMessage("Weather in Paris?"), paused.getResult().getOutput(), results)
			.advisors(SessionAdvisors.session(this.sessionId))
			.call()
			.content();

		assertThat(reply).isEqualTo("It is sunny.");
		Prompt log = new Prompt(this.sessionService.getActiveMessages(this.sessionId));
		assertThat(ScriptedChatModel.describe(log)).containsExactly("Weather in Paris?", "call:c1", "result:c1",
				"It is sunny.");
		assertThat(toolResults(log)).containsExactly("Sunny in Paris");
	}

	@Test
	void newMessageAfterFailedLoopAnswersCallInLog() {
		// A loop that failed after the reply was stored left the call without a result
		openCall();

		assertThat(say(client(), "Are you there?", "Yes.")).isEqualTo("Yes.");

		assertThat(ScriptedChatModel.describe(this.model.prompts().get(0))).containsExactly("Weather in Paris?",
				"call:c1", "result:c1", "Are you there?");
		assertThat(toolResults(this.model.prompts().get(0))).containsExactly(SessionTurnAdvisor.UNANSWERED_TOOL_RESULT);
	}

	@Test
	void answeredCallsAreNotAnsweredAgain() {
		ChatClient client = client();
		this.model.thenCall("c1", "Paris").thenAnswer("It is sunny.");
		say(client, "Weather in Paris?");
		long version = this.sessionService.getEventVersion(this.sessionId);

		say(client, "Thanks", "You are welcome.");

		// Only the new turn's two messages were appended
		assertThat(this.sessionService.getEventVersion(this.sessionId)).isEqualTo(version + 2);
		assertThat(toolResults(new Prompt(this.sessionService.getActiveMessages(this.sessionId))))
			.containsExactly("\"Sunny in Paris\"");
	}

	@Test
	void unansweredCallIsAnsweredAfterAnotherAppendMovedLog() {
		SessionService moving = Mockito.spy(this.sessionService);
		// The first version-checked write loses to an unrelated append, a compaction
		// for example; the reply is still open, so the write is tried again
		Mockito.doReturn(false).doCallRealMethod().when(moving).appendEvents(anyString(), anyList(), anyLong());
		openCall();

		assertThat(say(looped(moving, weather()), "Are you there?", "Yes.")).isEqualTo("Yes.");

		assertThat(ScriptedChatModel.describe(new Prompt(this.sessionService.getActiveMessages(this.sessionId))))
			.containsExactly("Weather in Paris?", "call:c1", "result:c1", "Are you there?", "Yes.");
		Mockito.verify(moving, Mockito.times(2)).appendEvents(anyString(), anyList(), anyLong());
	}

	@Test
	void unansweredCallIsLeftToWriterThatStoredResultsFirst() {
		SessionService raced = Mockito.spy(this.sessionService);
		// Another writer, a resume on another instance for example, stores the results
		// between the version read and the write
		ToolResponseMessage results = ToolResponseMessage.builder()
			.responses(List.of(new ToolResponseMessage.ToolResponse("c1", "get_weather", "Sunny in Paris")))
			.build();
		Mockito.doAnswer(invocation -> {
			this.sessionService.appendMessage(this.sessionId, results);
			return false;
		}).doCallRealMethod().when(raced).appendEvents(anyString(), anyList(), anyLong());
		openCall();

		say(looped(raced, weather()), "Are you there?", "Yes.");

		assertThat(toolResults(new Prompt(this.sessionService.getActiveMessages(this.sessionId))))
			.containsExactly("Sunny in Paris");
		Mockito.verify(raced, Mockito.times(1)).appendEvents(anyString(), anyList(), anyLong());
	}

	/** A session whose conversation ends with a reply's tool call that has no result. */
	private void openCall() {
		this.sessionService.findOrCreate(CreateSessionRequest.builder().id(this.sessionId).build());
		this.sessionService.appendMessage(this.sessionId, new UserMessage("Weather in Paris?"));
		this.sessionService.appendMessage(this.sessionId, ScriptedChatModel.toolCall("c1", "Paris"));
	}

	private ChatClient looped(SessionService service, ToolCallback... tools) {
		return ChatClient.builder(this.model)
			.defaultAdvisors(SessionTurnAdvisor.builder(service).build(), ToolCallingAdvisor.builder().build(),
					SessionMemoryAdvisor.builder(service).build())
			.defaultTools((Object[]) tools)
			.build();
	}

	private ToolCallback gatedWeather() {
		return tool("get_weather", "Sunny in ", ToolMetadata.builder().requiresConfirmation(true).build());
	}

	private ChatClient client() {
		return client(weather(), ToolCallingAdvisor.builder().build());
	}

	private ChatClient client(ToolCallback tool, ToolCallingAdvisor toolCalling) {
		return client(tool, SessionTurnAdvisor.builder(this.sessionService).build(), toolCalling);
	}

	private ChatClient client(ToolCallback tool, Advisor... advisors) {
		return ChatClient.builder(this.model)
			.defaultAdvisors(advisors)
			.defaultAdvisors(SessionMemoryAdvisor.builder(this.sessionService).build())
			.defaultTools(tool)
			.build();
	}

	/**
	 * The turn advisor around an explicit tool-calling loop, with the memory advisor
	 * inside.
	 */
	private ChatClient looped(ToolCallback... tools) {
		return ChatClient.builder(this.model)
			.defaultAdvisors(SessionTurnAdvisor.builder(this.sessionService).build(),
					ToolCallingAdvisor.builder().build(), SessionMemoryAdvisor.builder(this.sessionService).build())
			.defaultTools((Object[]) tools)
			.build();
	}

	private String say(ChatClient client, String text) {
		return client.prompt()
			.user(text)
			.advisors(a -> a.param(SessionMemoryAdvisor.SESSION_ID_CONTEXT_KEY, this.sessionId))
			.call()
			.content();
	}

	private String say(ChatClient client, String text, String reply) {
		this.model.thenAnswer(reply);
		return say(client, text);
	}

	private ToolCallback tool(String name, String result, ToolMetadata metadata) {
		return FunctionToolCallback.builder(name, (City city) -> {
			this.ran.add(name);
			return result + city.city();
		}).description("A tool about a city").inputType(City.class).toolMetadata(metadata).build();
	}

	private static AssistantMessage.ToolCall call(String id, String tool, String city) {
		return new AssistantMessage.ToolCall(id, "function", tool, "{\"city\":\"" + city + "\"}");
	}

	private static ChatResponse calls(AssistantMessage.ToolCall... calls) {
		return new ChatResponse(
				List.of(new Generation(AssistantMessage.builder().content("").toolCalls(List.of(calls)).build())));
	}

	private static List<String> toolResults(Prompt prompt) {
		return prompt.getInstructions()
			.stream()
			.filter(ToolResponseMessage.class::isInstance)
			.map(ToolResponseMessage.class::cast)
			.flatMap(results -> results.getResponses().stream())
			.map(ToolResponseMessage.ToolResponse::responseData)
			.toList();
	}

	private static ToolCallback weather() {
		return FunctionToolCallback.builder("get_weather", (City city) -> "Sunny in " + city.city())
			.description("The weather in a city")
			.inputType(City.class)
			.build();
	}

	private static ChatResponse answer(String text) {
		return new ChatResponse(List.of(new Generation(new AssistantMessage(text))));
	}

	private Session session() {
		return this.sessionService.findById(this.sessionId);
	}

	private static void await(BooleanSupplier condition) throws InterruptedException {
		for (int i = 0; i < 100 && !condition.getAsBoolean(); i++) {
			Thread.sleep(50);
		}
		assertThat(condition.getAsBoolean()).isTrue();
	}

	@Test
	void streamedCallCarriesCallersContextToSessionCalls() throws InterruptedException {
		ThreadLocal<String> caller = new ThreadLocal<>();
		ContextRegistry.getInstance()
			.registerThreadLocalAccessor("test.caller", caller::get, caller::set, caller::remove);
		AtomicReference<String> seenByCompaction = new AtomicReference<>();
		AtomicReference<String> seenByMemory = new AtomicReference<>();
		CountDownLatch compacted = new CountDownLatch(1);
		CompactionStrategy recording = request -> {
			seenByCompaction.set(caller.get());
			compacted.countDown();
			return CompactionResult.unchanged();
		};
		ChatClient client = ChatClient.builder(this.model)
			.defaultAdvisors(
					SessionTurnAdvisor.builder(this.sessionService)
						.compactionTrigger(request -> true)
						.compactionStrategy(recording)
						.build(),
					ToolCallingAdvisor.builder().build(),
					SessionMemoryAdvisor.builder(this.sessionService).messageFilter(message -> {
						seenByMemory.set(caller.get());
						return true;
					}).build())
			.build();
		this.model.thenAnswer("Hi!");
		try {
			caller.set("alice");
			client.prompt()
				.user("Hello")
				.advisors(a -> a.param(SessionMemoryAdvisor.SESSION_ID_CONTEXT_KEY, this.sessionId))
				.stream()
				.content()
				.blockLast();

			assertThat(compacted.await(5, TimeUnit.SECONDS)).isTrue();
			assertThat(seenByMemory).hasValue("alice");
			assertThat(seenByCompaction).hasValue("alice");
		}
		finally {
			caller.remove();
			ContextRegistry.getInstance().removeThreadLocalAccessor("test.caller");
		}
	}

	@Test
	void streamedCallCarriesReactorContextToSessionCalls() throws InterruptedException {
		// A reactive caller, under WebFlux for example, has no thread locals: its
		// security context travels in the Reactor context
		ThreadLocal<String> caller = new ThreadLocal<>();
		ContextRegistry.getInstance()
			.registerThreadLocalAccessor("test.caller", caller::get, caller::set, caller::remove);
		AtomicReference<String> seenByCompaction = new AtomicReference<>();
		AtomicReference<String> seenByMemory = new AtomicReference<>();
		CountDownLatch compacted = new CountDownLatch(1);
		CompactionStrategy recording = request -> {
			seenByCompaction.set(caller.get());
			compacted.countDown();
			return CompactionResult.unchanged();
		};
		ChatClient client = ChatClient.builder(this.model)
			.defaultAdvisors(
					SessionTurnAdvisor.builder(this.sessionService)
						.compactionTrigger(request -> true)
						.compactionStrategy(recording)
						.build(),
					ToolCallingAdvisor.builder().build(),
					SessionMemoryAdvisor.builder(this.sessionService).messageFilter(message -> {
						seenByMemory.set(caller.get());
						return true;
					}).build())
			.build();
		this.model.thenAnswer("Hi!");
		try {
			client.prompt()
				.user("Hello")
				.advisors(a -> a.param(SessionMemoryAdvisor.SESSION_ID_CONTEXT_KEY, this.sessionId))
				.stream()
				.content()
				.contextWrite(context -> context.put("test.caller", "bob"))
				.blockLast();

			assertThat(compacted.await(5, TimeUnit.SECONDS)).isTrue();
			assertThat(seenByMemory).hasValue("bob");
			assertThat(seenByCompaction).hasValue("bob");
			assertThat(caller.get()).isNull();
		}
		finally {
			caller.remove();
			ContextRegistry.getInstance().removeThreadLocalAccessor("test.caller");
		}
	}

	record City(String city) {
	}

	/** Keeps the newest turn, once released. */
	static final class HeldCompaction implements CompactionStrategy {

		final CountDownLatch started = new CountDownLatch(1);

		final CountDownLatch release = new CountDownLatch(1);

		final AtomicInteger calls = new AtomicInteger();

		@Override
		public CompactionResult compact(CompactionRequest request) {
			this.calls.incrementAndGet();
			this.started.countDown();
			try {
				this.release.await(5, TimeUnit.SECONDS);
				return WindowCompactionStrategy.builder().lastEvents(2).build().compact(request);
			}
			catch (InterruptedException ex) {
				Thread.currentThread().interrupt();
				throw new IllegalStateException(ex);
			}
		}

	}

}
