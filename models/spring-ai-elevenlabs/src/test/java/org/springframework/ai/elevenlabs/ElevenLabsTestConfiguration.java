/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.elevenlabs;

import org.springframework.ai.elevenlabs.api.ElevenLabsApi;
import org.springframework.ai.elevenlabs.api.ElevenLabsVoicesApi;
import org.springframework.ai.model.SimpleApiKey;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.util.StringUtils;

/**
 * Configuration class for the ElevenLabs API.
 *
 * @author Alexandros Pappas
 */
@SpringBootConfiguration
public class ElevenLabsTestConfiguration {

	@Bean
	public ElevenLabsApi elevenLabsApi() {
		return ElevenLabsApi.builder().apiKey(getApiKey()).build();
	}

	@Bean
	public ElevenLabsVoicesApi elevenLabsVoicesApi() {
		return ElevenLabsVoicesApi.builder().apiKey(getApiKey()).build();
	}

	private SimpleApiKey getApiKey() {
		String apiKey = System.getenv("ELEVEN_LABS_API_KEY");
		if (!StringUtils.hasText(apiKey)) {
			throw new IllegalArgumentException(
					"You must provide an API key.  Put it in an environment variable under the name ELEVEN_LABS_API_KEY");
		}
		return new SimpleApiKey(apiKey);
	}

	@Bean
	public ElevenLabsTextToSpeechModel elevenLabsSpeechModel() {
		return ElevenLabsTextToSpeechModel.builder().elevenLabsApi(elevenLabsApi()).build();
	}

}
