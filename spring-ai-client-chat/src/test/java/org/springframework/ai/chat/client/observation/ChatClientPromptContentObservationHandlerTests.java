/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.client.observation;

import java.util.List;

import io.micrometer.observation.Observation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ChatClientPromptContentObservationHandler}.
 *
 * @author Thomas Vitale
 * @author Jonatan Ivanov
 */
@ExtendWith(OutputCaptureExtension.class)
class ChatClientPromptContentObservationHandlerTests {

	private final ChatClientPromptContentObservationHandler observationHandler = new ChatClientPromptContentObservationHandler();

	@Test
	void whenNotSupportedObservationContextThenReturnFalse() {
		var context = new Observation.Context();
		assertThat(this.observationHandler.supportsContext(context)).isFalse();
	}

	@Test
	void whenSupportedObservationContextThenReturnTrue() {
		var context = ChatClientObservationContext.builder()
			.request(ChatClientRequest.builder().prompt(new Prompt(List.of())).build())
			.build();
		assertThat(this.observationHandler.supportsContext(context)).isTrue();
	}

	@Test
	void whenEmptyPromptThenOutputNothing(CapturedOutput output) {
		var context = ChatClientObservationContext.builder()
			.request(ChatClientRequest.builder().prompt(new Prompt(List.of())).build())
			.build();
		this.observationHandler.onStop(context);
		assertThat(output).containsIgnoringNewLines("""
				INFO  o.s.a.c.c.o.ChatClientPromptContentObservationHandler -- Chat Client Prompt Content:
				[]
				""");
	}

	@Test
	void whenPromptWithTextThenOutputIt(CapturedOutput output) {
		var context = ChatClientObservationContext.builder()
			.request(ChatClientRequest.builder().prompt(new Prompt("supercalifragilisticexpialidocious")).build())
			.build();
		this.observationHandler.onStop(context);
		assertThat(output).containsIgnoringNewLines("""
				INFO  o.s.a.c.c.o.ChatClientPromptContentObservationHandler -- Chat Client Prompt Content:
				["user":"supercalifragilisticexpialidocious"]
				""");
	}

	@Test
	void whenPromptWithMessagesThenOutputIt(CapturedOutput output) {
		var context = ChatClientObservationContext.builder()
			.request(ChatClientRequest.builder()
				.prompt(new Prompt(List.of(new SystemMessage("you're a chimney sweep"),
						new UserMessage("supercalifragilisticexpialidocious"))))
				.build())
			.build();
		this.observationHandler.onStop(context);
		assertThat(output).containsIgnoringNewLines("""
				INFO  o.s.a.c.c.o.ChatClientPromptContentObservationHandler -- Chat Client Prompt Content:
				["system":"you're a chimney sweep", "user":"supercalifragilisticexpialidocious"]
				""");
	}

}
