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

package org.springframework.ai.google.genai.tts;

import java.util.Optional;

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
 * Unit tests for {@link GoogleGenAiTextToSpeechConnectionDetails}.
 *
 * @author Olivier Le Quellec
 * @author Christian Tzolov
 */
class GoogleGenAiTextToSpeechConnectionDetailsTests {

	@Test
	void builderDefaultsLocationToGlobal() {
		Client client = mock(Client.class);

		GoogleGenAiTextToSpeechConnectionDetails details = GoogleGenAiTextToSpeechConnectionDetails.builder()
			.projectId("my-project")
			.genAiClient(client)
			.build();

		assertThat(details.getProjectId()).isEqualTo("my-project");
		assertThat(details.getLocation()).isEqualTo(GoogleGenAiTextToSpeechConnectionDetails.DEFAULT_LOCATION);
		assertThat(details.getGenAiClient()).isSameAs(client);
	}

	@Test
	void builderKeepsExplicitLocation() {
		GoogleGenAiTextToSpeechConnectionDetails details = GoogleGenAiTextToSpeechConnectionDetails.builder()
			.projectId("my-project")
			.location("us")
			.genAiClient(mock(Client.class))
			.build();

		assertThat(details.getLocation()).isEqualTo("us");
	}

	@Test
	void vertexModeBuildsClientWithProjectAndLocation() {
		GoogleGenAiTextToSpeechConnectionDetails details = GoogleGenAiTextToSpeechConnectionDetails.builder()
			.projectId("my-project")
			.location("eu")
			.credentials(mock(com.google.auth.oauth2.GoogleCredentials.class))
			.build();

		assertThat(details.getGenAiClient().vertexAI()).isTrue();
		assertThat(details.getGenAiClient().project()).isEqualTo("my-project");
		assertThat(details.getGenAiClient().location()).isEqualTo("eu");
	}

	@Test
	void builderWithoutProjectIdThrows() {
		assertThatThrownBy(() -> GoogleGenAiTextToSpeechConnectionDetails.builder().build())
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("Project ID must be provided");
	}

	@Test
	void apiKeyModeBuildsGeminiDeveloperApiClient() {
		GoogleGenAiTextToSpeechConnectionDetails details = GoogleGenAiTextToSpeechConnectionDetails.builder()
			.apiKey("test-api-key")
			.build();

		assertThat(details.getApiKey()).isEqualTo("test-api-key");
		assertThat(details.getProjectId()).isNull();
		assertThat(details.getLocation()).isEqualTo(GoogleGenAiTextToSpeechConnectionDetails.DEFAULT_LOCATION);
		assertThat(details.getGenAiClient().vertexAI()).isFalse();
		assertThat(details.getGenAiClient().apiKey()).isEqualTo("test-api-key");
	}

	@Test
	void apiKeyTakesPrecedenceOverVertexSettings() {
		GoogleGenAiTextToSpeechConnectionDetails details = GoogleGenAiTextToSpeechConnectionDetails.builder()
			.apiKey("test-api-key")
			.projectId("my-project")
			.location("eu")
			.build();

		assertThat(details.getGenAiClient().vertexAI()).isFalse();
		assertThat(details.getGenAiClient().apiKey()).isEqualTo("test-api-key");
	}

	@Test
	void apiKeyClientIsBuiltForTheBetaApiVersion() {
		Client client = GoogleGenAiTextToSpeechConnectionDetails.builder().apiKey("test-key").build().getGenAiClient();
		// The environment of the SDK can turn an API-key client into a Vertex AI one,
		// or name another version.
		Assumptions.assumeThat(client.vertexAI()).isFalse();
		Assumptions.assumeThat(StringUtils.hasText(System.getenv("GOOGLE_GENAI_API_VERSION"))).isFalse();

		// The SDK defaults to v1, which doesn't serve every model and feature.
		assertThat(apiVersion(client)).contains("v1beta");
	}

	@Test
	void apiKeyClientUsesTheBetaApiVersionUnlessTheEnvironmentNamesOne() {
		assertThat(apiVersion(GoogleGenAiTextToSpeechConnectionDetails
			.apiKeyClient(Client.builder().apiKey("test-key").vertexAI(false), null))).contains("v1beta");
		assertThat(apiVersion(GoogleGenAiTextToSpeechConnectionDetails
			.apiKeyClient(Client.builder().apiKey("test-key").vertexAI(false), " "))).contains("v1beta");

		// The SDK reads the variable itself, so the client is left as the SDK builds it.
		Client plainClient = Client.builder().apiKey("test-key").vertexAI(false).build();
		assertThat(apiVersion(GoogleGenAiTextToSpeechConnectionDetails
			.apiKeyClient(Client.builder().apiKey("test-key").vertexAI(false), "v1")))
			.isEqualTo(apiVersion(plainClient));
	}

	@Test
	void apiKeyClientForVertexAiKeepsTheApiVersionOfTheSdk() {
		Client.Builder expressMode = Client.builder().apiKey("test-key").vertexAI(true);

		Client client = GoogleGenAiTextToSpeechConnectionDetails.apiKeyClient(expressMode);

		assertThat(client.vertexAI()).isTrue();
		assertThat(apiVersion(client)).isEqualTo(apiVersion(expressMode.build()));
	}

	private static Optional<String> apiVersion(Client client) {
		ApiClient apiClient = (ApiClient) ReflectionTestUtils.getField(client, "apiClient");
		assertThat(apiClient).isNotNull();
		return apiClient.httpOptions().apiVersion();
	}

}
