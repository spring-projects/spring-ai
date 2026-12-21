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
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ChatClientCompletionObservationHandler}.
 *
 * @author Jonatan Ivanov
 */
@ExtendWith(OutputCaptureExtension.class)
class ChatClientCompletionObservationHandlerTests {

	private final ChatClientCompletionObservationHandler observationHandler = new ChatClientCompletionObservationHandler();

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
	void whenEmptyResponseThenOutputNothing(CapturedOutput output) {
		var context = ChatClientObservationContext.builder()
			.request(ChatClientRequest.builder().prompt(new Prompt(List.of())).build())
			.build();
		var response = ChatClientResponse.builder()
			.chatResponse(ChatResponse.builder().generations(List.of(new Generation(new AssistantMessage("")))).build())
			.build();
		context.setResponse(response);

		this.observationHandler.onStop(context);
		assertThat(output).containsIgnoringNewLines("""
				INFO  o.s.a.c.c.o.ChatClientCompletionObservationHandler -- Chat Client Completion:
				[]
				""");
	}

	@Test
	void whenNullResponseThenOutputNothing(CapturedOutput output) {
		var context = ChatClientObservationContext.builder()
			.request(ChatClientRequest.builder().prompt(new Prompt(List.of())).build())
			.build();

		this.observationHandler.onStop(context);
		assertThat(output).containsIgnoringNewLines("""
				INFO  o.s.a.c.c.o.ChatClientCompletionObservationHandler -- Chat Client Completion:
				[]
				""");
	}

	@Test
	void whenResponseWithTextThenOutputIt(CapturedOutput output) {
		var context = ChatClientObservationContext.builder()
			.request(ChatClientRequest.builder().prompt(new Prompt(List.of())).build())
			.build();
		var response = ChatClientResponse.builder()
			.chatResponse(ChatResponse.builder()
				.generations(List.of(new Generation(new AssistantMessage("Test message"))))
				.build())
			.build();
		context.setResponse(response);

		this.observationHandler.onStop(context);
		assertThat(output).containsIgnoringNewLines("""
				INFO  o.s.a.c.c.o.ChatClientCompletionObservationHandler -- Chat Client Completion:
				["Test message"]
				""");
	}

}
