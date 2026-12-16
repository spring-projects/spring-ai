/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.audio.transcription;

import org.springframework.ai.chat.metadata.EmptyUsage;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.model.MutableResponseMetadata;

/**
 * Metadata associated with an audio transcription response.
 *
 * @author Piotr Olaszewski
 */
public class AudioTranscriptionResponseMetadata extends MutableResponseMetadata {

	private Usage usage = new EmptyUsage();

	/**
	 * Returns AI provider specific metadata on API usage.
	 * @return AI provider specific metadata on API usage.
	 * @see Usage
	 * @since 2.0.2
	 */
	public Usage getUsage() {
		return this.usage;
	}

	/**
	 * Sets the AI provider specific metadata on API usage.
	 * @param usage the API usage metadata
	 * @since 2.0.2
	 */
	public void setUsage(Usage usage) {
		this.usage = usage;
	}

}
