/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.audio.transcription.observation;

import org.junit.jupiter.api.Test;

import org.springframework.ai.audio.transcription.AudioTranscriptionPrompt;
import org.springframework.ai.observation.conventions.AiOperationType;
import org.springframework.core.io.ByteArrayResource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link TranscriptionModelObservationContext}.
 *
 * @author Christian Tzolov
 */
class TranscriptionModelObservationContextTests {

	@Test
	void whenMandatoryFieldsThenReturn() {
		var context = TranscriptionModelObservationContext.builder()
			.prompt(new AudioTranscriptionPrompt(new ByteArrayResource(new byte[] { 1 }), () -> "whisper-1"))
			.provider("superprovider")
			.build();

		assertThat(context).isNotNull();
		assertThat(context.isStreaming()).isFalse();
		assertThat(context.getOperationType()).isEqualTo(AiOperationType.TRANSCRIPTION.value());
		assertThat(context.getOperationMetadata().provider()).isEqualTo("superprovider");
		assertThat(context.getRequest().getOptions().getModel()).isEqualTo("whisper-1");
	}

	@Test
	void whenStreamingThenIsStreaming() {
		var context = TranscriptionModelObservationContext.builder()
			.prompt(new AudioTranscriptionPrompt(new ByteArrayResource(new byte[] { 1 })))
			.provider("superprovider")
			.streaming(true)
			.build();

		assertThat(context.isStreaming()).isTrue();
	}

	@Test
	void whenPromptIsNullThenThrow() {
		assertThatThrownBy(() -> TranscriptionModelObservationContext.builder().provider("superprovider").build())
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessage("prompt cannot be null");
	}

	@Test
	void whenProviderIsNullThenThrow() {
		assertThatThrownBy(() -> TranscriptionModelObservationContext.builder()
			.prompt(new AudioTranscriptionPrompt(new ByteArrayResource(new byte[] { 1 })))
			.build()).isInstanceOf(IllegalArgumentException.class).hasMessage("provider cannot be null or empty");
	}

}
