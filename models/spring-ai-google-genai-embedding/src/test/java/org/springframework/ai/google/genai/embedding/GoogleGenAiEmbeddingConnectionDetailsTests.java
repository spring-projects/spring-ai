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

package org.springframework.ai.google.genai.embedding;

import java.util.Optional;

import com.google.genai.ApiClient;
import com.google.genai.Client;
import org.assertj.core.api.Assumptions;
import org.junit.jupiter.api.Test;

import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.util.StringUtils;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link GoogleGenAiEmbeddingConnectionDetails}.
 *
 * @author Christian Tzolov
 */
class GoogleGenAiEmbeddingConnectionDetailsTests {

	@Test
	void apiKeyClientIsBuiltForTheBetaApiVersion() {
		Client client = GoogleGenAiEmbeddingConnectionDetails.builder().apiKey("test-key").build().getGenAiClient();
		// The environment of the SDK can turn an API-key client into a Vertex AI one,
		// or name another version.
		Assumptions.assumeThat(client.vertexAI()).isFalse();
		Assumptions.assumeThat(StringUtils.hasText(System.getenv("GOOGLE_GENAI_API_VERSION"))).isFalse();

		// The SDK defaults to v1, which doesn't serve every model and feature.
		assertThat(apiVersion(client)).contains("v1beta");
	}

	@Test
	void apiKeyClientUsesTheBetaApiVersionUnlessTheEnvironmentNamesOne() {
		assertThat(apiVersion(GoogleGenAiEmbeddingConnectionDetails
			.apiKeyClient(Client.builder().apiKey("test-key").vertexAI(false), null))).contains("v1beta");
		assertThat(apiVersion(GoogleGenAiEmbeddingConnectionDetails
			.apiKeyClient(Client.builder().apiKey("test-key").vertexAI(false), " "))).contains("v1beta");

		// The SDK reads the variable itself, so the client is left as the SDK builds it.
		Client plainClient = Client.builder().apiKey("test-key").vertexAI(false).build();
		assertThat(apiVersion(GoogleGenAiEmbeddingConnectionDetails
			.apiKeyClient(Client.builder().apiKey("test-key").vertexAI(false), "v1")))
			.isEqualTo(apiVersion(plainClient));
	}

	@Test
	void apiKeyClientForVertexAiKeepsTheApiVersionOfTheSdk() {
		Client.Builder expressMode = Client.builder().apiKey("test-key").vertexAI(true);

		Client client = GoogleGenAiEmbeddingConnectionDetails.apiKeyClient(expressMode);

		assertThat(client.vertexAI()).isTrue();
		assertThat(apiVersion(client)).isEqualTo(apiVersion(expressMode.build()));
	}

	private static Optional<String> apiVersion(Client client) {
		ApiClient apiClient = (ApiClient) ReflectionTestUtils.getField(client, "apiClient");
		assertThat(apiClient).isNotNull();
		return apiClient.httpOptions().apiVersion();
	}

}
