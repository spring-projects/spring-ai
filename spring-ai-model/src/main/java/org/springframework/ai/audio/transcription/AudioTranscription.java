/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.audio.transcription;

import java.util.Objects;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.model.ModelResult;

/**
 * Represents a response returned by the AI.
 *
 * @author Michael Lavelle
 * @author Piotr Olaszewski
 * @since 0.8.1
 */
public class AudioTranscription implements ModelResult<String> {

	private final String text;

	private AudioTranscriptionMetadata transcriptionMetadata = AudioTranscriptionMetadata.NULL;

	public AudioTranscription(String text) {
		this.text = text;
	}

	@Override
	public String getOutput() {
		return this.text;
	}

	@Override
	public AudioTranscriptionMetadata getMetadata() {
		return this.transcriptionMetadata;
	}

	public AudioTranscription withTranscriptionMetadata(AudioTranscriptionMetadata transcriptionMetadata) {
		this.transcriptionMetadata = transcriptionMetadata;
		return this;
	}

	@Override
	public boolean equals(@Nullable Object o) {
		if (this == o) {
			return true;
		}
		if (!(o instanceof AudioTranscription that)) {
			return false;
		}
		return Objects.equals(this.text, that.text)
				&& Objects.equals(this.transcriptionMetadata, that.transcriptionMetadata);
	}

	@Override
	public int hashCode() {
		return Objects.hash(this.text, this.transcriptionMetadata);
	}

	@Override
	public String toString() {
		return "Transcript{" + "text=" + this.text + ", transcriptionMetadata=" + this.transcriptionMetadata + '}';
	}

}
