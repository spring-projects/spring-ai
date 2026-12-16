/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.elevenlabs.autoconfigure;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.elevenlabs.api.ElevenLabsApi;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for the ElevenLabs API connection.
 *
 * @author Alexandros Pappas
 */
@ConfigurationProperties(ElevenLabsConnectionProperties.CONFIG_PREFIX)
public class ElevenLabsConnectionProperties {

	public static final String CONFIG_PREFIX = "spring.ai.elevenlabs";

	/**
	 * ElevenLabs API access key.
	 */
	private @Nullable String apiKey;

	/**
	 * ElevenLabs API base URL.
	 */
	private String baseUrl = ElevenLabsApi.DEFAULT_BASE_URL;

	public @Nullable String getApiKey() {
		return this.apiKey;
	}

	public void setApiKey(@Nullable String apiKey) {
		this.apiKey = apiKey;
	}

	public String getBaseUrl() {
		return this.baseUrl;
	}

	public void setBaseUrl(String baseUrl) {
		this.baseUrl = baseUrl;
	}

}
