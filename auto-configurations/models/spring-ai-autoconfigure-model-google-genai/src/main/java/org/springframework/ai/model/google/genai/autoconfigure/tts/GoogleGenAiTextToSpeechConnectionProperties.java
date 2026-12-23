/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.google.genai.autoconfigure.tts;

import org.jspecify.annotations.Nullable;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.core.io.Resource;

/**
 * Connection properties for the Google GenAI Gemini-TTS text-to-speech model, backed by
 * the Google GenAI SDK ({@code com.google.genai}).
 * <p>
 * Two authentication modes are supported: the Gemini Developer API ({@code api-key} only)
 * and Vertex AI ({@code project-id} + {@code location} with Application Default
 * Credentials or an explicit service account via {@code credentials-uri}).
 *
 * @author Olivier Le Quellec
 * @since 2.0.2
 */
@ConfigurationProperties(GoogleGenAiTextToSpeechConnectionProperties.CONFIG_PREFIX)
public class GoogleGenAiTextToSpeechConnectionProperties {

	public static final String CONFIG_PREFIX = "spring.ai.google.genai";

	/**
	 * The API key for the Gemini Developer API. When set, the Gemini Developer API is
	 * used instead of Vertex AI and no Google Cloud project is required.
	 */
	private @Nullable String apiKey;

	/**
	 * The Google Cloud project ID (required for Vertex AI mode).
	 */
	private @Nullable String projectId;

	/**
	 * The Vertex AI location (e.g. {@code global}, {@code us}, {@code eu}).
	 */
	private @Nullable String location = "global";

	/**
	 * URI to Google Cloud credentials (optional; Application Default Credentials are used
	 * when unset). Only applies to Vertex AI.
	 */
	private @Nullable Resource credentialsUri;

	public @Nullable String getApiKey() {
		return this.apiKey;
	}

	public void setApiKey(@Nullable String apiKey) {
		this.apiKey = apiKey;
	}

	public @Nullable String getProjectId() {
		return this.projectId;
	}

	public void setProjectId(@Nullable String projectId) {
		this.projectId = projectId;
	}

	public @Nullable String getLocation() {
		return this.location;
	}

	public void setLocation(@Nullable String location) {
		this.location = location;
	}

	public @Nullable Resource getCredentialsUri() {
		return this.credentialsUri;
	}

	public void setCredentialsUri(@Nullable Resource credentialsUri) {
		this.credentialsUri = credentialsUri;
	}

}
