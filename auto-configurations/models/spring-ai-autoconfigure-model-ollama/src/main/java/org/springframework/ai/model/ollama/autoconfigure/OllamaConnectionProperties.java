/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.ollama.autoconfigure;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Ollama connection autoconfiguration properties.
 *
 * @author Christian Tzolov
 * @since 0.8.0
 */
@ConfigurationProperties(OllamaConnectionProperties.CONFIG_PREFIX)
public class OllamaConnectionProperties {

	public static final String CONFIG_PREFIX = "spring.ai.ollama";

	/**
	 * Base URL where Ollama API server is running.
	 */
	private String baseUrl = "http://localhost:11434";

	public String getBaseUrl() {
		return this.baseUrl;
	}

	public void setBaseUrl(String baseUrl) {
		this.baseUrl = baseUrl;
	}

}
