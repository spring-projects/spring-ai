/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.observation;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ChatModelObservationContext}.
 *
 * @author Thomas Vitale
 */
class ChatModelObservationContextTests {

	@Test
	void whenMandatoryRequestOptionsThenReturn() {
		var observationContext = ChatModelObservationContext.builder()
			.prompt(generatePrompt(ChatOptions.builder().model("supermodel").build()))
			.provider("superprovider")
			.build();

		assertThat(observationContext).isNotNull();
	}

	@Test
	void whenStreamingNotSetThenDefaultToFalse() {
		var observationContext = ChatModelObservationContext.builder()
			.prompt(generatePrompt(ChatOptions.builder().model("supermodel").build()))
			.provider("superprovider")
			.build();

		assertThat(observationContext.isStreaming()).isFalse();
	}

	@Test
	void whenStreamingTrueThenReturn() {
		var observationContext = ChatModelObservationContext.builder()
			.prompt(generatePrompt(ChatOptions.builder().model("supermodel").build()))
			.provider("superprovider")
			.streaming(true)
			.build();

		assertThat(observationContext.isStreaming()).isTrue();
	}

	@Test
	void whenStreamingFalseThenReturn() {
		var observationContext = ChatModelObservationContext.builder()
			.prompt(generatePrompt(ChatOptions.builder().model("supermodel").build()))
			.provider("superprovider")
			.streaming(false)
			.build();

		assertThat(observationContext.isStreaming()).isFalse();
	}

	@Test
	void whenFirstChunkReceivedThenRecordElapsedTime() {
		var observationContext = ChatModelObservationContext.builder()
			.prompt(generatePrompt(ChatOptions.builder().model("supermodel").build()))
			.provider("superprovider")
			.streaming(true)
			.build();

		observationContext.recordTimeToFirstChunk();

		assertThat(observationContext.getTimeToFirstChunk()).isNotNull().isGreaterThanOrEqualTo(Duration.ZERO);
	}

	@Test
	void whenNotStreamingThenDoNotRecordElapsedTime() {
		var observationContext = ChatModelObservationContext.builder()
			.prompt(generatePrompt(ChatOptions.builder().model("supermodel").build()))
			.provider("superprovider")
			.build();

		observationContext.recordTimeToFirstChunk();

		assertThat(observationContext.getTimeToFirstChunk()).isNull();
	}

	private Prompt generatePrompt(ChatOptions chatOptions) {
		return new Prompt("hello", chatOptions);
	}

}
