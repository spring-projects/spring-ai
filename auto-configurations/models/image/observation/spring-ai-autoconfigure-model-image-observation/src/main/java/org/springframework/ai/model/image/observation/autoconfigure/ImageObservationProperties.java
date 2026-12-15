/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.image.observation.autoconfigure;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for image model observations.
 *
 * @author Thomas Vitale
 * @author Christian Tzolov
 * @since 1.0.0
 */
@ConfigurationProperties(ImageObservationProperties.CONFIG_PREFIX)
public class ImageObservationProperties {

	public static final String CONFIG_PREFIX = "spring.ai.image.observations";

	/**
	 * Whether to log the prompt content in the observations.
	 */
	private boolean logPrompt = false;

	public boolean isLogPrompt() {
		return this.logPrompt;
	}

	public void setLogPrompt(boolean logPrompt) {
		this.logPrompt = logPrompt;
	}

}
