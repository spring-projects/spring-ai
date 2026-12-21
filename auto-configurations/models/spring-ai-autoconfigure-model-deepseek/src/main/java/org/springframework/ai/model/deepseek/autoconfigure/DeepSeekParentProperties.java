/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.deepseek.autoconfigure;

import org.jspecify.annotations.Nullable;

/**
 * Parent properties for DeepSeek.
 *
 * @author Geng Rong
 */
public class DeepSeekParentProperties {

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
