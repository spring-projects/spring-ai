/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.observation;

import java.util.List;

import io.micrometer.observation.Observation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ChatModelCompletionObservationHandler}.
 *
 * @author Thomas Vitale
 * @author Jonatan Ivanov
 */
@ExtendWith(OutputCaptureExtension.class)
class ChatModelCompletionObservationHandlerTests {

	private final ChatModelCompletionObservationHandler observationHandler = new ChatModelCompletionObservationHandler();

	@Test
	void whenNotSupportedObservationContextThenReturnFalse() {
		var context = new Observation.Context();
		assertThat(this.observationHandler.supportsContext(context)).isFalse();
	}

	@Test
	void whenSupportedObservationContextThenReturnTrue() {
		var context = ChatModelObservationContext.builder()
			.prompt(generatePrompt(ChatOptions.builder().model("mistral").build()))
			.provider("superprovider")
			.build();
		assertThat(this.observationHandler.supportsContext(context)).isTrue();
	}

	@Test
	void whenEmptyResponseThenOutputNothing(CapturedOutput output) {
		var context = ChatModelObservationContext.builder()
			.prompt(generatePrompt(ChatOptions.builder().model("mistral").build()))
			.provider("superprovider")
			.build();
		this.observationHandler.onStop(context);
		assertThat(output).containsIgnoringNewLines("""
				INFO  o.s.a.c.o.ChatModelCompletionObservationHandler -- Chat Model Completion:
				[]
				""");
	}

	@Test
	void whenEmptyCompletionThenOutputNothing(CapturedOutput output) {
		var context = ChatModelObservationContext.builder()
			.prompt(generatePrompt(ChatOptions.builder().model("mistral").build()))
			.provider("superprovider")
			.build();
		context.setResponse(new ChatResponse(List.of(new Generation(new AssistantMessage("")))));
		this.observationHandler.onStop(context);
		assertThat(output).containsIgnoringNewLines("""
				INFO  o.s.a.c.o.ChatModelCompletionObservationHandler -- Chat Model Completion:
				[]
				""");
	}

	@Test
	void whenCompletionWithTextThenOutputIt(CapturedOutput output) {
		var context = ChatModelObservationContext.builder()
			.prompt(generatePrompt(ChatOptions.builder().model("mistral").build()))
			.provider("superprovider")
			.build();
		context.setResponse(new ChatResponse(List.of(new Generation(new AssistantMessage("say please")),
				new Generation(new AssistantMessage("seriously, say please")))));
		this.observationHandler.onStop(context);
		assertThat(output).containsIgnoringNewLines("""
				INFO  o.s.a.c.o.ChatModelCompletionObservationHandler -- Chat Model Completion:
				["say please", "seriously, say please"]
				""");
	}

	private Prompt generatePrompt(ChatOptions chatOptions) {
		return new Prompt("supercalifragilisticexpialidocious", chatOptions);
	}

}
