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

package org.springframework.ai.google.genai.transcription;

import java.util.Optional;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.genai.ApiClient;
import com.google.genai.Client;
import org.assertj.core.api.Assumptions;
import org.junit.jupiter.api.Test;

import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.util.StringUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link GoogleGenAiTranscriptionConnectionDetails}.
 *
 * @author Olivier Le Quellec
 * @author Christian Tzolov
 */
class GoogleGenAiTranscriptionConnectionDetailsTests {

	@Test
	void customClientWins() {
		Client customClient = mock(Client.class);

		GoogleGenAiTranscriptionConnectionDetails connectionDetails = GoogleGenAiTranscriptionConnectionDetails
			.builder()
			.client(customClient)
			.apiKey("ignored-key")
			.projectId("ignored-project")
			.build();

		assertThat(connectionDetails.getGenAiClient()).isSameAs(customClient);
	}

	@Test
	void missingApiKeyAndProjectIdThrows() {
		assertThatThrownBy(() -> GoogleGenAiTranscriptionConnectionDetails.builder().build())
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining(
					"Either an API key (Gemini Developer API) or a project ID (Vertex AI) must be provided");
	}

	@Test
	void apiKeyBuildsGeminiDeveloperApiClient() {
		GoogleGenAiTranscriptionConnectionDetails connectionDetails = GoogleGenAiTranscriptionConnectionDetails
			.builder()
			.apiKey("test-key")
			.build();

		assertThat(connectionDetails.getGenAiClient()).isNotNull();
	}

	@Test
	void projectIdBuildsVertexAiClient() {
		GoogleGenAiTranscriptionConnectionDetails connectionDetails = GoogleGenAiTranscriptionConnectionDetails
			.builder()
			.projectId("test-project")
			.credentials(mock(com.google.auth.oauth2.GoogleCredentials.class))
			.build();

		assertThat(connectionDetails.getGenAiClient()).isNotNull();
	}

	@Test
	void projectIdWithExplicitLocationBuildsVertexAiClient() {
		GoogleGenAiTranscriptionConnectionDetails connectionDetails = GoogleGenAiTranscriptionConnectionDetails
			.builder()
			.projectId("test-project")
			.location("us-central1")
			.credentials(mock(com.google.auth.oauth2.GoogleCredentials.class))
			.build();

		assertThat(connectionDetails.getGenAiClient()).isNotNull();
	}

	@Test
	void defaultLocationIsGlobal() {
		assertThat(GoogleGenAiTranscriptionConnectionDetails.DEFAULT_LOCATION).isEqualTo("global");
	}

	@Test
	void apiKeyClientIsBuiltForTheBetaApiVersion() {
		Client client = GoogleGenAiTranscriptionConnectionDetails.builder().apiKey("test-key").build().getGenAiClient();
		// The environment of the SDK can turn an API-key client into a Vertex AI one,
		// or name another version.
		Assumptions.assumeThat(client.vertexAI()).isFalse();
		Assumptions.assumeThat(StringUtils.hasText(System.getenv("GOOGLE_GENAI_API_VERSION"))).isFalse();

		// The SDK defaults to v1, which doesn't serve every model and feature.
		assertThat(apiVersion(client)).contains("v1beta");
	}

	@Test
	void apiKeyClientUsesTheBetaApiVersionUnlessTheEnvironmentNamesOne() {
		assertThat(apiVersion(GoogleGenAiTranscriptionConnectionDetails
			.apiKeyClient(Client.builder().apiKey("test-key").vertexAI(false), null))).contains("v1beta");
		assertThat(apiVersion(GoogleGenAiTranscriptionConnectionDetails
			.apiKeyClient(Client.builder().apiKey("test-key").vertexAI(false), " "))).contains("v1beta");

		// The SDK reads the variable itself, so the client is left as the SDK builds it.
		Client plainClient = Client.builder().apiKey("test-key").vertexAI(false).build();
		assertThat(apiVersion(GoogleGenAiTranscriptionConnectionDetails
			.apiKeyClient(Client.builder().apiKey("test-key").vertexAI(false), "v1")))
			.isEqualTo(apiVersion(plainClient));
	}

	@Test
	void apiKeyClientForVertexAiKeepsTheApiVersionOfTheSdk() {
		Client.Builder expressMode = Client.builder().apiKey("test-key").vertexAI(true);

		Client client = GoogleGenAiTranscriptionConnectionDetails.apiKeyClient(expressMode);

		assertThat(client.vertexAI()).isTrue();
		assertThat(apiVersion(client)).isEqualTo(apiVersion(expressMode.build()));
	}

	@Test
	void vertexAiClientKeepsTheApiVersionOfTheSdk() {
		GoogleCredentials credentials = mock(GoogleCredentials.class);
		Client client = GoogleGenAiTranscriptionConnectionDetails.builder()
			.projectId("test-project")
			.credentials(credentials)
			.build()
			.getGenAiClient();
		Client plainClient = Client.builder()
			.project("test-project")
			.location(GoogleGenAiTranscriptionConnectionDetails.DEFAULT_LOCATION)
			.credentials(credentials)
			.vertexAI(true)
			.build();

		assertThat(apiVersion(client)).isEqualTo(apiVersion(plainClient));
	}

	private static Optional<String> apiVersion(Client client) {
		ApiClient apiClient = (ApiClient) ReflectionTestUtils.getField(client, "apiClient");
		assertThat(apiClient).isNotNull();
		return apiClient.httpOptions().apiVersion();
	}

}
