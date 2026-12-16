/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.google.genai.transcription;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.audio.transcription.AudioTranscriptionResponseMetadata;
import org.springframework.ai.chat.metadata.Usage;

/**
 * {@link AudioTranscriptionResponseMetadata} implementation for the Google GenAI (Gemini)
 * transcription API.
 *
 * @author Olivier Le Quellec
 * @since 2.1.0
 */
public class GoogleGenAiAudioTranscriptionMetadata extends AudioTranscriptionResponseMetadata {

	private final @Nullable String modelVersion;

	public GoogleGenAiAudioTranscriptionMetadata(@Nullable String modelVersion, @Nullable Usage usage) {
		this.modelVersion = modelVersion;
		if (usage != null) {
			this.setUsage(usage);
		}
	}

	/**
	 * Returns the name of the model that generated the transcription, if available.
	 * @return the model version, or {@code null}
	 */
	public @Nullable String getModelVersion() {
		return this.modelVersion;
	}

}
