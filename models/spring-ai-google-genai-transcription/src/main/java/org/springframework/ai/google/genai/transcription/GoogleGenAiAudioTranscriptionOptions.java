/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.google.genai.transcription;

import java.util.List;
import java.util.Objects;

import com.google.genai.types.AudioTranscriptionConfigMode;
import org.jspecify.annotations.Nullable;

import org.springframework.ai.audio.transcription.AudioTranscriptionOptions;

/**
 * Options for Google GenAI (Gemini) audio transcription. The audio is sent inline to a
 * Gemini transcription model through the {@code com.google.genai} SDK.
 *
 * @author Olivier Le Quellec
 * @since 2.1.0
 */
public class GoogleGenAiAudioTranscriptionOptions implements AudioTranscriptionOptions {

	/**
	 * The default Gemini transcription model name.
	 */
	public static final String DEFAULT_MODEL_NAME = "gemini-3.5-transcribe";

	/**
	 * The default instruction sent alongside the audio.
	 */
	public static final String DEFAULT_TRANSCRIPTION_PROMPT = "Transcribe the audio.";

	/**
	 * The Gemini transcription model to use (e.g. {@code gemini-3.5-transcribe}).
	 */
	private final @Nullable String model;

	/**
	 * Natural-language instruction guiding the transcription (e.g. formatting, vocabulary
	 * hints). Overrides {@link #DEFAULT_TRANSCRIPTION_PROMPT} when set.
	 */
	private final @Nullable String prompt;

	/**
	 * BCP-47 language code of the audio (e.g. {@code en-US}), applied through the
	 * {@code AudioTranscriptionConfig}. The language is detected automatically when not
	 * set.
	 */
	private final @Nullable String language;

	/**
	 * Sampling temperature to use for the transcription request.
	 */
	private final @Nullable Float temperature;

	/**
	 * The maximum cumulative probability of tokens to consider when sampling (nucleus
	 * sampling).
	 */
	private final @Nullable Float topP;

	/**
	 * The maximum number of tokens to consider when sampling (top-k sampling).
	 */
	private final @Nullable Float topK;

	/**
	 * The maximum number of tokens to generate in the transcription.
	 */
	private final @Nullable Integer maxOutputTokens;

	/**
	 * Sequences where the model stops generating the transcription.
	 */
	private final @Nullable List<String> stopSequences;

	/**
	 * Seed used for deterministic sampling.
	 */
	private final @Nullable Integer seed;

	/**
	 * Transcription mode applied through the {@code AudioTranscriptionConfig} (e.g.
	 * {@link AudioTranscriptionConfigMode.Known#SMART} for smart transcription, which
	 * removes filler words and formats the transcript).
	 */
	private final AudioTranscriptionConfigMode.@Nullable Known transcriptionMode;

	protected GoogleGenAiAudioTranscriptionOptions(@Nullable String model, @Nullable String prompt,
			@Nullable String language, @Nullable Float temperature, @Nullable Float topP, @Nullable Float topK,
			@Nullable Integer maxOutputTokens, @Nullable List<String> stopSequences, @Nullable Integer seed,
			AudioTranscriptionConfigMode.@Nullable Known transcriptionMode) {
		this.model = model;
		this.prompt = prompt;
		this.language = language;
		this.temperature = temperature;
		this.topP = topP;
		this.topK = topK;
		this.maxOutputTokens = maxOutputTokens;
		this.stopSequences = stopSequences != null ? List.copyOf(stopSequences) : null;
		this.seed = seed;
		this.transcriptionMode = transcriptionMode;
	}

	public static Builder builder() {
		return new Builder();
	}

	@Override
	public String getModel() {
		return this.model != null ? this.model : DEFAULT_MODEL_NAME;
	}

	public @Nullable String getPrompt() {
		return this.prompt;
	}

	public @Nullable String getLanguage() {
		return this.language;
	}

	public @Nullable Float getTemperature() {
		return this.temperature;
	}

	public @Nullable Float getTopP() {
		return this.topP;
	}

	public @Nullable Float getTopK() {
		return this.topK;
	}

	public @Nullable Integer getMaxOutputTokens() {
		return this.maxOutputTokens;
	}

	public @Nullable List<String> getStopSequences() {
		return this.stopSequences;
	}

	public @Nullable Integer getSeed() {
		return this.seed;
	}

	/**
	 * Return the transcription mode.
	 * @since 2.1.2
	 */
	public AudioTranscriptionConfigMode.@Nullable Known getTranscriptionMode() {
		return this.transcriptionMode;
	}

	@Override
	public boolean equals(@Nullable Object o) {
		if (o == null || getClass() != o.getClass()) {
			return false;
		}
		final GoogleGenAiAudioTranscriptionOptions that = (GoogleGenAiAudioTranscriptionOptions) o;
		return Objects.equals(this.model, that.model) && Objects.equals(this.prompt, that.prompt)
				&& Objects.equals(this.language, that.language) && Objects.equals(this.temperature, that.temperature)
				&& Objects.equals(this.topP, that.topP) && Objects.equals(this.topK, that.topK)
				&& Objects.equals(this.maxOutputTokens, that.maxOutputTokens)
				&& Objects.equals(this.stopSequences, that.stopSequences) && Objects.equals(this.seed, that.seed)
				&& Objects.equals(this.transcriptionMode, that.transcriptionMode);
	}

	@Override
	public int hashCode() {
		return Objects.hash(this.model, this.prompt, this.language, this.temperature, this.topP, this.topK,
				this.maxOutputTokens, this.stopSequences, this.seed, this.transcriptionMode);
	}

	public static final class Builder {

		private @Nullable String model;

		private @Nullable String prompt;

		private @Nullable String language;

		private @Nullable Float temperature;

		private @Nullable Float topP;

		private @Nullable Float topK;

		private @Nullable Integer maxOutputTokens;

		private @Nullable List<String> stopSequences;

		private @Nullable Integer seed;

		private AudioTranscriptionConfigMode.@Nullable Known transcriptionMode;

		private Builder() {
		}

		/**
		 * Initializes this builder with the values of the given options.
		 * @param options the options to copy from
		 * @return this builder
		 */
		public Builder from(GoogleGenAiAudioTranscriptionOptions options) {
			this.model = options.getModel();
			this.prompt = options.getPrompt();
			this.language = options.getLanguage();
			this.temperature = options.getTemperature();
			this.topP = options.getTopP();
			this.topK = options.getTopK();
			this.maxOutputTokens = options.getMaxOutputTokens();
			this.stopSequences = options.getStopSequences();
			this.seed = options.getSeed();
			this.transcriptionMode = options.getTranscriptionMode();
			return this;
		}

		/**
		 * Merges the given runtime options into this builder. Non-null runtime values
		 * override the current builder values.
		 * @param options the runtime options to merge, may be {@code null} or a different
		 * {@link AudioTranscriptionOptions} implementation (only the model is merged in
		 * that case)
		 * @return this builder
		 */
		public Builder merge(@Nullable AudioTranscriptionOptions options) {
			if (options == null) {
				return this;
			}
			if (options instanceof GoogleGenAiAudioTranscriptionOptions googleOptions) {
				if (googleOptions.model != null) {
					this.model = googleOptions.model;
				}
				if (googleOptions.getPrompt() != null) {
					this.prompt = googleOptions.getPrompt();
				}
				if (googleOptions.getLanguage() != null) {
					this.language = googleOptions.getLanguage();
				}
				if (googleOptions.getTemperature() != null) {
					this.temperature = googleOptions.getTemperature();
				}
				if (googleOptions.getTopP() != null) {
					this.topP = googleOptions.getTopP();
				}
				if (googleOptions.getTopK() != null) {
					this.topK = googleOptions.getTopK();
				}
				if (googleOptions.getMaxOutputTokens() != null) {
					this.maxOutputTokens = googleOptions.getMaxOutputTokens();
				}
				if (googleOptions.getStopSequences() != null) {
					this.stopSequences = googleOptions.getStopSequences();
				}
				if (googleOptions.getSeed() != null) {
					this.seed = googleOptions.getSeed();
				}
				if (googleOptions.getTranscriptionMode() != null) {
					this.transcriptionMode = googleOptions.getTranscriptionMode();
				}
			}
			else if (options.getModel() != null) {
				this.model = options.getModel();
			}
			return this;
		}

		public Builder model(@Nullable String model) {
			this.model = model;
			return this;
		}

		public Builder prompt(@Nullable String prompt) {
			this.prompt = prompt;
			return this;
		}

		public Builder language(@Nullable String language) {
			this.language = language;
			return this;
		}

		public Builder temperature(@Nullable Float temperature) {
			this.temperature = temperature;
			return this;
		}

		public Builder topP(@Nullable Float topP) {
			this.topP = topP;
			return this;
		}

		public Builder topK(@Nullable Float topK) {
			this.topK = topK;
			return this;
		}

		public Builder maxOutputTokens(@Nullable Integer maxOutputTokens) {
			this.maxOutputTokens = maxOutputTokens;
			return this;
		}

		public Builder stopSequences(@Nullable List<String> stopSequences) {
			this.stopSequences = stopSequences;
			return this;
		}

		public Builder seed(@Nullable Integer seed) {
			this.seed = seed;
			return this;
		}

		/**
		 * Sets the transcription mode applied through the
		 * {@code AudioTranscriptionConfig}. Use
		 * {@link AudioTranscriptionConfigMode.Known#SMART} to enable smart transcription.
		 * @param transcriptionMode the transcription mode
		 * @return this builder
		 * @since 2.1.2
		 */
		public Builder transcriptionMode(AudioTranscriptionConfigMode.@Nullable Known transcriptionMode) {
			this.transcriptionMode = transcriptionMode;
			return this;
		}

		public GoogleGenAiAudioTranscriptionOptions build() {
			return new GoogleGenAiAudioTranscriptionOptions(this.model, this.prompt, this.language, this.temperature,
					this.topP, this.topK, this.maxOutputTokens, this.stopSequences, this.seed, this.transcriptionMode);
		}

	}

}
