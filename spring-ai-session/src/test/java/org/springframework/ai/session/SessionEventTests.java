/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.session;

import java.util.Map;

import org.junit.jupiter.api.Test;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.UserMessage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests for the typed {@link SessionEvent}: a message event versus every other kind.
 *
 * @author Christian Tzolov
 */
class SessionEventTests {

	@Test
	void messageEventIsDefaultType() {
		SessionEvent event = SessionEvent.builder().sessionId("s").message(new UserMessage("hi")).build();

		assertThat(event.getType()).isEqualTo(EventType.MESSAGE);
		assertThat(event.hasMessage()).isTrue();
		assertThat(event.getMessage().getText()).isEqualTo("hi");
		assertThat(event.getMessageType()).isEqualTo(MessageType.USER);
		assertThat(event.isTurnStart()).isTrue();
		assertThat(event.getPayload()).isEmpty();
	}

	@Test
	void messageEventRequiresMessage() {
		assertThatThrownBy(() -> SessionEvent.builder().sessionId("s").build())
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("MESSAGE");
		assertThatThrownBy(() -> SessionEvent.builder().sessionId("s").type(EventType.MESSAGE).build())
			.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void nonMessageEventCarriesPayloadAndNoMessage() {
		SessionEvent event = SessionEvent.builder()
			.sessionId("s")
			.type(EventType.of("STATUS"))
			.payload("status", "IDLE")
			.payload("stopReason", "END_TURN")
			.build();

		assertThat(event.getType()).isEqualTo(EventType.of("STATUS"));
		assertThat(event.hasMessage()).isFalse();
		assertThat(event.getPayload()).containsEntry("status", "IDLE").containsEntry("stopReason", "END_TURN");
		assertThat(event.isTurnStart()).isFalse();
		assertThat(event.hasToolCalls()).isFalse();
		assertThatThrownBy(event::getMessage).isInstanceOf(IllegalStateException.class).hasMessageContaining("STATUS");
		assertThatThrownBy(event::getMessageType).isInstanceOf(IllegalStateException.class);
	}

	@Test
	void nonMessageEventRejectsMessage() {
		assertThatThrownBy(() -> SessionEvent.builder()
			.sessionId("s")
			.type(EventType.of("USAGE"))
			.message(new AssistantMessage("no"))
			.build()).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("USAGE");
	}

	@Test
	void payloadIsCopiedAndImmutable() {
		Map<String, Object> payload = new java.util.HashMap<>(Map.of("a", 1));
		SessionEvent event = SessionEvent.builder().sessionId("s").type(EventType.of("USAGE")).payload(payload).build();
		payload.put("b", 2);

		assertThat(event.getPayload()).containsOnlyKeys("a");
		assertThatThrownBy(() -> event.getPayload().put("c", 3)).isInstanceOf(UnsupportedOperationException.class);
	}

}
