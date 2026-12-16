/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.audio.tts;

import reactor.core.publisher.Flux;

import org.springframework.ai.model.StreamingModel;

/**
 * Interface for the streaming text to speech model.
 *
 * @author Alexandros Pappas
 */
@FunctionalInterface
public interface StreamingTextToSpeechModel extends StreamingModel<TextToSpeechPrompt, TextToSpeechResponse> {

	default Flux<byte[]> stream(String text) {
		TextToSpeechPrompt prompt = new TextToSpeechPrompt(text);
		return stream(prompt).map(response -> (response.getResult() == null || response.getResult().getOutput() == null)
				? new byte[0] : response.getResult().getOutput());
	}

	default Flux<byte[]> stream(String text, TextToSpeechOptions options) {
		TextToSpeechPrompt prompt = new TextToSpeechPrompt(text, options);
		return stream(prompt).map(response -> (response.getResult() == null || response.getResult().getOutput() == null)
				? new byte[0] : response.getResult().getOutput());
	}

	@Override
	Flux<TextToSpeechResponse> stream(TextToSpeechPrompt prompt);

}
