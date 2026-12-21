/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.audio.transcription;

import org.springframework.ai.model.ResultMetadata;

/**
 * Metadata associated with an audio transcription result.
 *
 * @author Michael Lavelle
 * @author Piotr Olaszewski
 * @since 0.8.1
 */
public interface AudioTranscriptionMetadata extends ResultMetadata {

	AudioTranscriptionMetadata NULL = AudioTranscriptionMetadata.create();

	/**
	 * Factory method used to construct a new {@link AudioTranscriptionMetadata}
	 * @return a new {@link AudioTranscriptionMetadata}
	 */
	static AudioTranscriptionMetadata create() {
		return new AudioTranscriptionMetadata() {

		};
	}

}
