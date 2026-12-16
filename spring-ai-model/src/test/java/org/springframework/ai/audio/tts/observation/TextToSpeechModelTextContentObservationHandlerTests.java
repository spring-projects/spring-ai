/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.audio.tts.observation;

import io.micrometer.observation.Observation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.springframework.ai.audio.tts.TextToSpeechPrompt;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link TextToSpeechModelTextContentObservationHandler}.
 *
 * @author Christian Tzolov
 */
@ExtendWith(OutputCaptureExtension.class)
class TextToSpeechModelTextContentObservationHandlerTests {

	private final TextToSpeechModelTextContentObservationHandler observationHandler = new TextToSpeechModelTextContentObservationHandler();

	private static TextToSpeechModelObservationContext context(String text) {
		return TextToSpeechModelObservationContext.builder()
			.prompt(new TextToSpeechPrompt(text))
			.provider("superprovider")
			.build();
	}

	@Test
	void whenNotSupportedObservationContextThenReturnFalse() {
		assertThat(this.observationHandler.supportsContext(new Observation.Context())).isFalse();
	}

	@Test
	void whenSupportedObservationContextThenReturnTrue() {
		assertThat(this.observationHandler.supportsContext(context("Welcome"))).isTrue();
	}

	@Test
	void whenTextThenOutputText(CapturedOutput output) {
		this.observationHandler.onStop(context("Welcome to the show"));
		assertThat(output).containsIgnoringNewLines("""
				INFO  o.s.a.a.t.o.TextToSpeechModelTextContentObservationHandler -- Text To Speech Model Text Content:
				Welcome to the show
				""");
	}

	@Test
	void whenEmptyTextThenOutputNothing(CapturedOutput output) {
		this.observationHandler.onStop(context(""));
		assertThat(output).doesNotContain("Text To Speech Model Text Content");
	}

}
