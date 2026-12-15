/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.audio.tts.observation;

import org.junit.jupiter.api.Test;

import org.springframework.ai.audio.tts.TextToSpeechOptions;
import org.springframework.ai.audio.tts.TextToSpeechPrompt;
import org.springframework.ai.observation.conventions.AiOperationType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link TextToSpeechModelObservationContext}.
 *
 * @author Christian Tzolov
 */
class TextToSpeechModelObservationContextTests {

	@Test
	void whenMandatoryFieldsThenReturn() {
		var context = TextToSpeechModelObservationContext.builder()
			.prompt(new TextToSpeechPrompt("Welcome", TextToSpeechOptions.builder().model("tts-1").build()))
			.provider("superprovider")
			.build();

		assertThat(context).isNotNull();
		assertThat(context.isStreaming()).isFalse();
		assertThat(context.getOperationType()).isEqualTo(AiOperationType.TEXT_TO_SPEECH.value());
		assertThat(context.getOperationMetadata().provider()).isEqualTo("superprovider");
		assertThat(context.getRequest().getInstructions().getText()).isEqualTo("Welcome");
	}

	@Test
	void aPromptWithDefaultOptionsIsFine() {
		var context = TextToSpeechModelObservationContext.builder()
			.prompt(new TextToSpeechPrompt("Welcome")) // default options: no model
			.provider("superprovider")
			.build();

		assertThat(context.getRequest().getOptions().getModel()).isNull();
	}

	@Test
	void whenStreamingThenIsStreaming() {
		var context = TextToSpeechModelObservationContext.builder()
			.prompt(new TextToSpeechPrompt("Welcome"))
			.provider("superprovider")
			.streaming(true)
			.build();

		assertThat(context.isStreaming()).isTrue();
	}

	@Test
	void whenPromptIsNullThenThrow() {
		assertThatThrownBy(() -> TextToSpeechModelObservationContext.builder().provider("superprovider").build())
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessage("prompt cannot be null");
	}

	@Test
	void whenProviderIsEmptyThenThrow() {
		assertThatThrownBy(() -> TextToSpeechModelObservationContext.builder()
			.prompt(new TextToSpeechPrompt("Welcome"))
			.provider("")
			.build()).isInstanceOf(IllegalArgumentException.class).hasMessage("provider cannot be null or empty");
	}

}
