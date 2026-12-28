/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.google.genai.autoconfigure.transcription;

import java.util.List;

import com.google.genai.types.AudioTranscriptionConfigMode;
import org.jspecify.annotations.Nullable;

import org.springframework.ai.google.genai.transcription.GoogleGenAiAudioTranscriptionOptions;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for Google GenAI (Gemini) Transcription.
 *
 * @author Olivier Le Quellec
 * @since 2.1.0
 */
@ConfigurationProperties(GoogleGenAiTranscriptionProperties.CONFIG_PREFIX)
public class GoogleGenAiTranscriptionProperties {

	public static final String CONFIG_PREFIX = "spring.ai.google.genai.transcription";

	/**
	 * The Gemini transcription model to use.
	 */
	private @Nullable String model = GoogleGenAiAudioTranscriptionOptions.DEFAULT_MODEL_NAME;

	/**
	 * Natural-language instruction guiding the transcription.
	 */
	private @Nullable String prompt;

	/**
	 * BCP-47 language code of the audio (e.g. {@code en-US}).
	 */
	private @Nullable String language;

	/**
	 * Sampling temperature to use for the transcription request.
	 */
	private @Nullable Float temperature;

	/**
	 * The maximum cumulative probability of tokens to consider when sampling (nucleus
	 * sampling).
	 */
	private @Nullable Float topP;

	/**
	 * The maximum number of tokens to consider when sampling (top-k sampling).
	 */
	private @Nullable Float topK;

	/**
	 * The maximum number of tokens to generate in the transcription.
	 */
	private @Nullable Integer maxOutputTokens;

	/**
	 * Sequences where the model stops generating the transcription.
	 */
	private @Nullable List<String> stopSequences;

	/**
	 * Seed used for deterministic sampling.
	 */
	private @Nullable Integer seed;

	/**
	 * Transcription mode applied through the AudioTranscriptionConfig (e.g. SMART for
	 * smart transcription).
	 */
	private AudioTranscriptionConfigMode.@Nullable Known transcriptionMode;

	public @Nullable String getModel() {
		return this.model;
	}

	public void setModel(@Nullable String model) {
		this.model = model;
	}

	public @Nullable String getPrompt() {
		return this.prompt;
	}

	public void setPrompt(@Nullable String prompt) {
		this.prompt = prompt;
	}

	public @Nullable String getLanguage() {
		return this.language;
	}

	public void setLanguage(@Nullable String language) {
		this.language = language;
	}

	public @Nullable Float getTemperature() {
		return this.temperature;
	}

	public void setTemperature(@Nullable Float temperature) {
		this.temperature = temperature;
	}

	public @Nullable Float getTopP() {
		return this.topP;
	}

	public void setTopP(@Nullable Float topP) {
		this.topP = topP;
	}

	public @Nullable Float getTopK() {
		return this.topK;
	}

	public void setTopK(@Nullable Float topK) {
		this.topK = topK;
	}

	public @Nullable Integer getMaxOutputTokens() {
		return this.maxOutputTokens;
	}

	public void setMaxOutputTokens(@Nullable Integer maxOutputTokens) {
		this.maxOutputTokens = maxOutputTokens;
	}

	public @Nullable List<String> getStopSequences() {
		return this.stopSequences;
	}

	public void setStopSequences(@Nullable List<String> stopSequences) {
		this.stopSequences = stopSequences;
	}

	public @Nullable Integer getSeed() {
		return this.seed;
	}

	public void setSeed(@Nullable Integer seed) {
		this.seed = seed;
	}

	/**
	 * Return the transcription mode.
	 * @since 2.1.2
	 */
	public AudioTranscriptionConfigMode.@Nullable Known getTranscriptionMode() {
		return this.transcriptionMode;
	}

	/**
	 * Set the transcription mode.
	 * @since 2.1.2
	 */
	public void setTranscriptionMode(AudioTranscriptionConfigMode.@Nullable Known transcriptionMode) {
		this.transcriptionMode = transcriptionMode;
	}

	public GoogleGenAiAudioTranscriptionOptions toOptions() {
		return GoogleGenAiAudioTranscriptionOptions.builder()
			.model(this.model)
			.prompt(this.prompt)
			.language(this.language)
			.temperature(this.temperature)
			.topP(this.topP)
			.topK(this.topK)
			.maxOutputTokens(this.maxOutputTokens)
			.stopSequences(this.stopSequences)
			.seed(this.seed)
			.transcriptionMode(this.transcriptionMode)
			.build();
	}

}
