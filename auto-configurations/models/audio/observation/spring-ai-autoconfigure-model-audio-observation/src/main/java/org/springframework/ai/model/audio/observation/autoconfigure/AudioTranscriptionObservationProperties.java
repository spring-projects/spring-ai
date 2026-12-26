/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.audio.observation.autoconfigure;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for transcription model observations.
 *
 * @author Christian Tzolov
 * @since 2.0.2
 */
@ConfigurationProperties(AudioTranscriptionObservationProperties.CONFIG_PREFIX)
public class AudioTranscriptionObservationProperties {

	public static final String CONFIG_PREFIX = "spring.ai.audio.transcription.observations";

	/**
	 * Whether to log the transcript returned by the model in the observations.
	 */
	private boolean logTranscript = false;

	public boolean isLogTranscript() {
		return this.logTranscript;
	}

	public void setLogTranscript(boolean logTranscript) {
		this.logTranscript = logTranscript;
	}

}
