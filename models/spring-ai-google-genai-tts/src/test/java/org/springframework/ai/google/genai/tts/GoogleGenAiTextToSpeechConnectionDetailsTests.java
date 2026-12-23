/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.google.genai.tts;

import java.util.Optional;

import com.google.genai.ApiClient;
import com.google.genai.Client;
import com.google.genai.types.HttpOptions;
import org.assertj.core.api.Assumptions;
import org.junit.jupiter.api.Test;

import org.springframework.test.util.ReflectionTestUtils;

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
		Assumptions.assumeThat(System.getenv("GOOGLE_GENAI_API_VERSION")).isNullOrEmpty();

		// The SDK defaults to v1, which doesn't serve every model and feature.
		assertThat(apiVersion(client)).contains("v1beta");
	}

	@Test
	void apiKeyClientKeepsTheApiVersionOfTheBuilder() {
		Client.Builder configured = Client.builder()
			.apiKey("test-key")
			.vertexAI(false)
			.httpOptions(HttpOptions.builder().apiVersion("v1alpha").build());

		assertThat(apiVersion(GoogleGenAiTextToSpeechConnectionDetails.apiKeyClient(configured))).contains("v1alpha");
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
