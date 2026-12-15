/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.google.genai.autoconfigure.decision;

import java.time.Duration;

import org.jspecify.annotations.Nullable;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Connection properties for the Google GenAI decision model. The Gemini Decisions API is
 * served by the Gemini Developer API only, so the connection takes an API key and has no
 * Vertex AI settings.
 *
 * @author Christian Tzolov
 * @since 2.1.1
 */
@ConfigurationProperties(GoogleGenAiDecisionConnectionProperties.CONFIG_PREFIX)
public class GoogleGenAiDecisionConnectionProperties {

	public static final String CONFIG_PREFIX = "spring.ai.google.genai.decision";

	/**
	 * The API key for the Gemini Developer API.
	 */
	private @Nullable String apiKey;

	/**
	 * The timeout of each attempt of a request.
	 */
	private Duration timeout = Duration.ofSeconds(120);

	public @Nullable String getApiKey() {
		return this.apiKey;
	}

	public void setApiKey(@Nullable String apiKey) {
		this.apiKey = apiKey;
	}

	public Duration getTimeout() {
		return this.timeout;
	}

	public void setTimeout(Duration timeout) {
		this.timeout = timeout;
	}

}
