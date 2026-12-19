/*
 * Copyright 2023-present the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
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
