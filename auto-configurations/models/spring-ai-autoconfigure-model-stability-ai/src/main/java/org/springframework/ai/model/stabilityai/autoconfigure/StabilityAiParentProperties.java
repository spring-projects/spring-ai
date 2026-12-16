/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.stabilityai.autoconfigure;

import org.jspecify.annotations.Nullable;

/**
 * Internal parent properties for the StabilityAI properties.
 *
 * @author Mark Pollack
 * @since 0.8.0
 */
class StabilityAiParentProperties {

	private @Nullable String apiKey;

	private @Nullable String baseUrl;

	public @Nullable String getApiKey() {
		return this.apiKey;
	}

	public void setApiKey(@Nullable String apiKey) {
		this.apiKey = apiKey;
	}

	public @Nullable String getBaseUrl() {
		return this.baseUrl;
	}

	public void setBaseUrl(@Nullable String baseUrl) {
		this.baseUrl = baseUrl;
	}

}
