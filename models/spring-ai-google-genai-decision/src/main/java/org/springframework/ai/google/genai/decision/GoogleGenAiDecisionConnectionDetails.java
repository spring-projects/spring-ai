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

package org.springframework.ai.google.genai.decision;

import java.time.Duration;

import com.google.genai.Client;
import com.google.genai.types.HttpOptions;
import org.jspecify.annotations.Nullable;

import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

/**
 * The connection a {@link GoogleGenAiDecisionModel} uses: a Google GenAI {@link Client}
 * for the Gemini Developer API, built from an API key or given as it is. The Gemini
 * Decisions API is not served by Vertex AI, so a client configured for Vertex AI is
 * rejected.
 *
 * <p>
 * The details also name the version of the API the decisions are requested from,
 * {@link #DEFAULT_API_VERSION} unless another one is set. It applies to the decision
 * requests whatever version the client defaults to, since the SDK client defaults to
 * {@code v1}, which doesn't serve the Decisions API.
 *
 * <p>
 * A client built from an API key gives each attempt of a request a timeout,
 * {@link #DEFAULT_TIMEOUT} unless another one is set, since the SDK client sets none and
 * would wait forever for an answer that doesn't come.
 *
 * @author Christian Tzolov
 * @since 2.1.1
 */
public final class GoogleGenAiDecisionConnectionDetails {

	/**
	 * The version of the Gemini Developer API that serves the Decisions API.
	 */
	public static final String DEFAULT_API_VERSION = "v1beta";

	/**
	 * The timeout of each attempt of a request, for a client built from an API key.
	 */
	public static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(120);

	private final Client genAiClient;

	private final String apiVersion;

	private GoogleGenAiDecisionConnectionDetails(Client genAiClient, String apiVersion) {
		Assert.isTrue(!genAiClient.vertexAI(), "The Gemini Decisions API is served by the Gemini Developer API only: "
				+ "use a client configured with an API key, not one for Vertex AI");
		this.genAiClient = genAiClient;
		this.apiVersion = apiVersion;
	}

	public static Builder builder() {
		return new Builder();
	}

	public Client getGenAiClient() {
		return this.genAiClient;
	}

	/**
	 * The version of the API the decisions are requested from.
	 */
	public String getApiVersion() {
		return this.apiVersion;
	}

	public static final class Builder {

		private @Nullable String apiKey;

		private @Nullable Client genAiClient;

		private @Nullable String apiVersion;

		private @Nullable Duration timeout;

		private Builder() {
		}

		/**
		 * The API key of the Gemini Developer API.
		 */
		public Builder apiKey(@Nullable String apiKey) {
			this.apiKey = apiKey;
			return this;
		}

		/**
		 * A custom {@link Client}, in which case the API key and the timeout set here are
		 * ignored.
		 */
		public Builder client(@Nullable Client genAiClient) {
			this.genAiClient = genAiClient;
			return this;
		}

		/**
		 * The version of the API to request the decisions from. Defaults to
		 * {@link #DEFAULT_API_VERSION}.
		 */
		public Builder apiVersion(@Nullable String apiVersion) {
			this.apiVersion = apiVersion;
			return this;
		}

		/**
		 * The timeout of each attempt of a request, for the client built from the API
		 * key. Defaults to {@link #DEFAULT_TIMEOUT}.
		 */
		public Builder timeout(@Nullable Duration timeout) {
			this.timeout = timeout;
			return this;
		}

		public GoogleGenAiDecisionConnectionDetails build() {
			String apiVersion = StringUtils.hasText(this.apiVersion) ? this.apiVersion : DEFAULT_API_VERSION;
			if (this.genAiClient != null) {
				return new GoogleGenAiDecisionConnectionDetails(this.genAiClient, apiVersion);
			}
			Assert.hasText(this.apiKey, "An API key of the Gemini Developer API must be provided");
			Duration timeout = this.timeout != null ? this.timeout : DEFAULT_TIMEOUT;
			Assert.isTrue(!timeout.isNegative() && !timeout.isZero(), "timeout must be positive");
			Client client = Client.builder()
				.apiKey(this.apiKey)
				// The environment of the SDK can ask for Vertex AI, which doesn't serve
				// the Decisions API.
				.vertexAI(false)
				.httpOptions(HttpOptions.builder().timeout(Math.toIntExact(timeout.toMillis())).build())
				.build();
			return new GoogleGenAiDecisionConnectionDetails(client, apiVersion);
		}

	}

}
