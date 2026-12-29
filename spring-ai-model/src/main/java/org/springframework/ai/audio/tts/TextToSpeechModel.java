/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.audio.tts;

import org.springframework.ai.model.Model;
import org.springframework.ai.model.ModelResult;

/**
 * Interface for the text to speech model.
 *
 * @author Alexandros Pappas
 * @author Sebastien Deleuze
 * @author guan xu
 */
public interface TextToSpeechModel extends Model<TextToSpeechPrompt, TextToSpeechResponse>, StreamingTextToSpeechModel {

	default byte[] call(String text) {
		return this.call(text, TextToSpeechOptions.builder().build());
	}

	default byte[] call(String text, TextToSpeechOptions options) {
		TextToSpeechPrompt prompt = new TextToSpeechPrompt(text, options);
		ModelResult<byte[]> result = call(prompt).getResult();
		if (result == null) {
			return new byte[0];
		}
		byte[] output = result.getOutput();
		return (output != null) ? output : new byte[0];
	}

	@Override
	TextToSpeechResponse call(TextToSpeechPrompt prompt);

	/**
	 * Gets the options for this model.
	 * @return the options
	 * @since 2.0.0
	 */
	default TextToSpeechOptions getOptions() {
		return TextToSpeechOptions.builder().build();
	}

	/**
	 * @deprecated use {@link #getOptions()} instead.
	 */
	@Deprecated(forRemoval = true)
	default TextToSpeechOptions getDefaultOptions() {
		return getOptions();
	}

}
