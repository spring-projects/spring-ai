/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.vertexai.autoconfigure.embedding;

import org.jspecify.annotations.Nullable;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.core.io.Resource;

/**
 * Configuration properties for Vertex AI Embedding.
 *
 * @author Christian Tzolov
 * @since 1.0.0
 */
@ConfigurationProperties(VertexAiEmbeddingConnectionProperties.CONFIG_PREFIX)
public class VertexAiEmbeddingConnectionProperties {

	public static final String CONFIG_PREFIX = "spring.ai.vertex.ai.embedding";

	/**
	 * Vertex AI Gemini project ID.
	 */
	private @Nullable String projectId;

	/**
	 * Vertex AI Gemini location.
	 */
	private @Nullable String location;

	/**
	 * URI to Vertex AI Gemini credentials (optional)
	 */
	private @Nullable Resource credentialsUri;

	/**
	 * Vertex AI Gemini API endpoint.
	 */
	private @Nullable String apiEndpoint;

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

	public @Nullable String getApiEndpoint() {
		return this.apiEndpoint;
	}

	public void setApiEndpoint(@Nullable String apiEndpoint) {
		this.apiEndpoint = apiEndpoint;
	}

}
