/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.audio.tts.observation;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.audio.tts.TextToSpeechPrompt;
import org.springframework.ai.audio.tts.TextToSpeechResponse;
import org.springframework.ai.model.observation.ModelObservationContext;
import org.springframework.ai.observation.AiOperationMetadata;
import org.springframework.ai.observation.conventions.AiOperationType;
import org.springframework.util.Assert;

/**
 * Context used to store metadata for text-to-speech model exchanges.
 *
 * @author Christian Tzolov
 * @author Olivier Le Quellec
 * @since 2.0.2
 */
public class TextToSpeechModelObservationContext
		extends ModelObservationContext<TextToSpeechPrompt, TextToSpeechResponse> {

	private final boolean streaming;

	TextToSpeechModelObservationContext(TextToSpeechPrompt prompt, String provider, boolean streaming) {
		super(prompt,
				AiOperationMetadata.builder()
					.operationType(AiOperationType.TEXT_TO_SPEECH.value())
					.provider(provider)
					.build());
		this.streaming = streaming;
	}

	/**
	 * Whether the request was made in streaming mode.
	 * @return {@code true} for a {@code stream()} call, {@code false} for a
	 * {@code call()}
	 */
	public boolean isStreaming() {
		return this.streaming;
	}

	public static Builder builder() {
		return new Builder();
	}

	public String getOperationType() {
		return AiOperationType.TEXT_TO_SPEECH.value();
	}

	public static final class Builder {

		private @Nullable TextToSpeechPrompt prompt;

		private @Nullable String provider;

		private boolean streaming;

		private Builder() {
		}

		public Builder prompt(TextToSpeechPrompt prompt) {
			this.prompt = prompt;
			return this;
		}

		public Builder provider(String provider) {
			this.provider = provider;
			return this;
		}

		/**
		 * Marks the request as made in streaming mode. Defaults to {@code false}.
		 * @param streaming whether the request is a {@code stream()} call
		 * @return this builder
		 */
		public Builder streaming(boolean streaming) {
			this.streaming = streaming;
			return this;
		}

		public TextToSpeechModelObservationContext build() {
			Assert.notNull(this.prompt, "prompt cannot be null");
			Assert.hasText(this.provider, "provider cannot be null or empty");
			return new TextToSpeechModelObservationContext(this.prompt, this.provider, this.streaming);
		}

	}

}
