/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.openai.autoconfigure;

import org.jspecify.annotations.Nullable;

import org.springframework.boot.autoconfigure.service.connection.ConnectionDetails;

/**
 * Details required to establish a connection to an OpenAI-compatible API.
 *
 * @author Thomas Vitale
 * @since 2.1.0
 */
public interface OpenAiConnectionDetails extends ConnectionDetails {

	/**
	 * The base URL of the OpenAI-compatible API, or {@code null} to let the client
	 * resolve its default (for example, from the {@code OPENAI_BASE_URL} environment
	 * variable).
	 * @return the base URL
	 */
	@Nullable String getBaseUrl();

	/**
	 * The API key used to authenticate against the OpenAI-compatible API. An empty string
	 * is the deliberate no-auth signal, while {@code null} means "not configured" and
	 * lets the client resolve a key from the environment.
	 * @return the API key
	 */
	@Nullable String getApiKey();

}
