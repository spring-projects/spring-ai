/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.elevenlabs.autoconfigure;

import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.restclient.autoconfigure.RestClientAutoConfiguration;
import org.springframework.boot.webclient.autoconfigure.WebClientAutoConfiguration;

/**
 * Utility class for ElevenLabs integration tests.
 *
 * @author Pawel Potaczala
 */
public final class ElevenLabsITUtil {

	private ElevenLabsITUtil() {
	}

	public static AutoConfigurations elevenLabsAutoConfig(Class<?>... additionalAutoConfigurations) {
		Class<?>[] dependencies = new Class[] { RestClientAutoConfiguration.class, WebClientAutoConfiguration.class };
		Class<?>[] allAutoConfigurations = new Class[dependencies.length + additionalAutoConfigurations.length];
		System.arraycopy(dependencies, 0, allAutoConfigurations, 0, dependencies.length);
		System.arraycopy(additionalAutoConfigurations, 0, allAutoConfigurations, dependencies.length,
				additionalAutoConfigurations.length);

		return AutoConfigurations.of(allAutoConfigurations);
	}

}
