/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.session.advisor;

import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.mockito.Mockito;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.InMemorySessionRepository;
import org.springframework.ai.session.MessageFilter;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.compaction.CompactionContext;
import org.springframework.ai.session.compaction.CompactionListener;
import org.springframework.ai.session.compaction.CompactionResult;
import org.springframework.ai.session.compaction.CompactionStrategy;
import org.springframework.ai.session.compaction.WindowCompactionStrategy;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link SessionAdvisors} with a {@link ChatClient} that registers its own tool-calling
 * loop.
 *
 * @author Christian Tzolov
 */
class SessionAdvisorsTests {

	private final ScriptedChatModel model = new ScriptedChatModel();

	private final SessionService sessionService = DefaultSessionService.builder()
		.sessionRepository(InMemorySessionRepository.builder().build())
		.build();

	private final String sessionId = "s1";

	@Test
	void turnAndMemoryAdvisorsInTheirOrder() {
		List<Advisor> advisors = SessionAdvisors.builder(this.sessionService).build();

		assertThat(advisors).hasExactlyElementsOfTypes(SessionTurnAdvisor.class, SessionMemoryAdvisor.class);
		assertThat(advisors).extracting(Advisor::getOrder).isSorted();
	}

	@Test
	void callRunsTurnWithHistory() {
		ChatClient client = client(SessionAdvisors.builder(this.sessionService).build());
		this.model.thenAnswer("Hi!").thenAnswer("Fine.");

		say(client, "Hello");
		say(client, "How are you?");

		assertThat(ScriptedChatModel.describe(this.model.prompts().get(1))).containsExactly("Hello", "Hi!",
				"How are you?");
	}

	@Test
	void memoryCustomizerConfiguresMemoryAdvisor() {
		ChatClient client = client(SessionAdvisors.builder(this.sessionService)
			.memory(memory -> memory.messageFilter(MessageFilter.byMessageType(MessageType.USER)))
			.build());
		this.model.thenAnswer("Hi!");

		say(client, "Hello");

		assertThat(this.sessionService.getActiveMessages(this.sessionId)).extracting(m -> m.getText())
			.containsExactly("Hello");
	}

	@Test
	void compactionAndMemoryCustomizersReachAdvisors() {
		AtomicInteger customized = new AtomicInteger();
		ChatClient client = client(SessionAdvisors.builder(this.sessionService)
			.compaction(request -> true, WindowCompactionStrategy.builder().lastEvents(2).build())
			.memory(memory -> customized.incrementAndGet())
			.memory(memory -> memory.messageFilter(MessageFilter.byMessageType(MessageType.USER)))
			.build());
		this.model.thenAnswer("Hi!").thenAnswer("Fine.");

		say(client, "Hello");
		say(client, "How are you?");

		// Both customizers ran: only the user messages were stored, and two events fit
		// the window
		assertThat(customized).hasValue(1);
		assertThat(ScriptedChatModel.describe(new Prompt(this.sessionService.getActiveMessages(this.sessionId))))
			.containsExactly("Hello", "How are you?");
	}

	@Test
	void listenerOnlyObservesCompactionWhenTheTriggerFires() {
		CompactionListener listener = Mockito.mock(CompactionListener.class);
		CompactionStrategy strategy = Mockito.mock(CompactionStrategy.class);
		Mockito.when(strategy.compact(Mockito.any())).thenReturn(CompactionResult.unchanged());
		ChatClient client = client(SessionAdvisors.builder(this.sessionService)
			.compaction(request -> request.currentTurnCount() >= 2, strategy)
			.compactionListener(listener)
			.build());
		this.model.thenAnswer("Hi!").thenAnswer("Fine.");

		say(client, "Hello");
		Mockito.verifyNoInteractions(listener, strategy);

		say(client, "How are you?");
		CompactionContext context = new CompactionContext(this.sessionId, 2, false);
		InOrder order = Mockito.inOrder(listener, strategy);
		order.verify(listener).onCompactionStarted(context);
		order.verify(strategy).compact(Mockito.any());
		order.verify(listener).onCompactionFinished(context, CompactionResult.unchanged());
		Mockito.verifyNoMoreInteractions(listener, strategy);
	}

	@Test
	void asyncCompactionReachesTurnAdvisor() throws Exception {
		SessionTurnAdvisorTests.HeldCompaction held = new SessionTurnAdvisorTests.HeldCompaction();
		List<Advisor> advisors = SessionAdvisors.builder(this.sessionService)
			.compaction(request -> true, held)
			.asyncCompaction(true)
			.build();
		SessionTurnAdvisor turn = (SessionTurnAdvisor) advisors.get(0);
		this.model.thenAnswer("Hi!");

		// The reply comes back while the compaction is held
		say(client(advisors), "Hello");
		assertThat(held.started.await(5, TimeUnit.SECONDS)).isTrue();
		assertThat(turn.isCompacting(this.sessionId)).isTrue();
		held.release.countDown();
		for (int i = 0; i < 100 && turn.isCompacting(this.sessionId); i++) {
			Thread.sleep(50);
		}
		assertThat(turn.isCompacting(this.sessionId)).isFalse();
	}

	private ChatClient client(List<Advisor> advisors, ToolCallback... tools) {
		return ChatClient.builder(this.model).defaultAdvisors(advisors).defaultTools((Object[]) tools).build();
	}

	private String say(ChatClient client, String text) {
		return client.prompt().user(text).advisors(SessionAdvisors.session(this.sessionId)).call().content();
	}

	@Test
	void autoRegisteredLoopRunsToolCallsThroughSession() {
		ToolCallback weather = FunctionToolCallback.builder("get_weather", (City city) -> "Sunny in " + city.city())
			.description("The weather in a city")
			.inputType(City.class)
			.build();
		ChatClient client = client(SessionAdvisors.builder(this.sessionService).build(), weather);
		this.model.thenCall("c1", "Lisbon").thenAnswer("Sunny.").thenAnswer("Fine.");

		say(client, "Weather in Lisbon?");
		say(client, "And you?");

		// The loop runs with its own history off: each round's prompt is rebuilt from the
		// session, without a blank system message
		assertThat(ScriptedChatModel.describe(new Prompt(this.sessionService.getActiveMessages(this.sessionId))))
			.containsExactly("Weather in Lisbon?", "call:c1", "result:c1", "Sunny.", "And you?", "Fine.");
		assertThat(this.model.prompts()).hasSize(3)
			.allSatisfy(prompt -> assertThat(prompt.getInstructions())
				.noneMatch(message -> message instanceof SystemMessage && message.getText().isBlank()));
		assertThat(ScriptedChatModel.describe(this.model.prompts().get(2))).containsExactly("Weather in Lisbon?",
				"call:c1", "result:c1", "Sunny.", "And you?");
	}

	record City(String city) {
	}

}
