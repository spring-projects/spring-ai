/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.audio.transcription;

import java.util.List;

import org.springframework.ai.model.ModelResponse;
import org.springframework.util.Assert;

/**
 * A response containing an audio transcription result.
 *
 * @author Michael Lavelle
 * @author Piotr Olaszewski
 * @since 0.8.1
 */
public class AudioTranscriptionResponse implements ModelResponse<AudioTranscription> {

	private final AudioTranscription transcript;

	private final AudioTranscriptionResponseMetadata transcriptionResponseMetadata;

	public AudioTranscriptionResponse(AudioTranscription transcript) {
		this(transcript, new AudioTranscriptionResponseMetadata());
	}

	public AudioTranscriptionResponse(AudioTranscription transcript,
			AudioTranscriptionResponseMetadata transcriptionResponseMetadata) {
		Assert.notNull(transcript, "AudioTranscription must not be null");
		Assert.notNull(transcriptionResponseMetadata, "AudioTranscriptionResponseMetadata must not be null");
		this.transcript = transcript;
		this.transcriptionResponseMetadata = transcriptionResponseMetadata;
	}

	@Override
	public AudioTranscription getResult() {
		return this.transcript;
	}

	@Override
	public List<AudioTranscription> getResults() {
		return List.of(this.transcript);
	}

	@Override
	public AudioTranscriptionResponseMetadata getMetadata() {
		return this.transcriptionResponseMetadata;
	}

}
