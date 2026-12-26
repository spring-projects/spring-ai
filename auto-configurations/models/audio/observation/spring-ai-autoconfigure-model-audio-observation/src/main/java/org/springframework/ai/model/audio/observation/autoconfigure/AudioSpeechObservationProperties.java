/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.audio.observation.autoconfigure;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for text-to-speech model observations.
 *
 * @author Christian Tzolov
 * @since 2.0.2
 */
@ConfigurationProperties(AudioSpeechObservationProperties.CONFIG_PREFIX)
public class AudioSpeechObservationProperties {

	public static final String CONFIG_PREFIX = "spring.ai.audio.speech.observations";

	/**
	 * Whether to log the text given to the model in the observations.
	 */
	private boolean logText = false;

	public boolean isLogText() {
		return this.logText;
	}

	public void setLogText(boolean logText) {
		this.logText = logText;
	}

}
