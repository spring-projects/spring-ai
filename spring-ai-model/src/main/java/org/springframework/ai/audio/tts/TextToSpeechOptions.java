/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.audio.tts;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.model.ModelOptions;

/**
 * Interface for text-to-speech model options. Defines the common, portable options that
 * should be supported by all implementations.
 *
 * @author Alexandros Pappas
 */
public interface TextToSpeechOptions extends ModelOptions {

	/**
	 * Creates a new {@link TextToSpeechOptions.Builder} to create the default
	 * {@link TextToSpeechOptions}.
	 * @return Returns a new {@link TextToSpeechOptions.Builder}.
	 */
	static TextToSpeechOptions.Builder builder() {
		return new DefaultTextToSpeechOptions.Builder();
	}

	/**
	 * Returns the model to use for text-to-speech.
	 * @return The model name.
	 */
	@Nullable String getModel();

	/**
	 * Returns the voice to use for text-to-speech.
	 * @return The voice identifier.
	 */
	@Nullable String getVoice();

	/**
	 * Returns the output format for the generated audio.
	 * @return The output format (e.g., "mp3", "wav").
	 */
	@Nullable String getFormat();

	/**
	 * Returns the speed of the generated speech.
	 * @return The speech speed.
	 */
	@Nullable Double getSpeed();

	/**
	 * Builder for {@link TextToSpeechOptions}.
	 */
	interface Builder {

		/**
		 * Sets the model to use for text-to-speech.
		 * @param model The model name.
		 * @return This builder.
		 */
		Builder model(String model);

		/**
		 * Sets the voice to use for text-to-speech.
		 * @param voice The voice identifier.
		 * @return This builder.
		 */
		Builder voice(String voice);

		/**
		 * Sets the output format for the generated audio.
		 * @param format The output format (e.g., "mp3", "wav").
		 * @return This builder.
		 */
		Builder format(String format);

		/**
		 * Sets the speed of the generated speech.
		 * @param speed The speech speed.
		 * @return This builder.
		 */
		Builder speed(Double speed);

		/**
		 * Builds the {@link TextToSpeechOptions}.
		 * @return The {@link TextToSpeechOptions}.
		 */
		TextToSpeechOptions build();

	}

}
