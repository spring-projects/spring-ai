/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.google.genai.autoconfigure;

import java.util.Optional;
import java.util.function.Function;

import com.google.genai.ApiClient;
import com.google.genai.Client;
import org.assertj.core.api.Assumptions;
import org.junit.jupiter.api.Test;

import org.springframework.ai.google.genai.embedding.GoogleGenAiEmbeddingConnectionDetails;
import org.springframework.ai.google.genai.image.GoogleGenAiImageConnectionDetails;
import org.springframework.ai.google.genai.transcription.GoogleGenAiTranscriptionConnectionDetails;
import org.springframework.ai.google.genai.tts.GoogleGenAiTextToSpeechConnectionDetails;
import org.springframework.ai.model.google.genai.autoconfigure.chat.GoogleGenAiChatAutoConfiguration;
import org.springframework.ai.model.google.genai.autoconfigure.embedding.GoogleGenAiEmbeddingConnectionAutoConfiguration;
import org.springframework.ai.model.google.genai.autoconfigure.image.GoogleGenAiImageConnectionAutoConfiguration;
import org.springframework.ai.model.google.genai.autoconfigure.transcription.GoogleGenAiTranscriptionConnectionAutoConfiguration;
import org.springframework.ai.model.google.genai.autoconfigure.tts.GoogleGenAiTextToSpeechConnectionAutoConfiguration;
import org.springframework.ai.model.tool.autoconfigure.ToolCallingAutoConfiguration;
import org.springframework.ai.retry.autoconfigure.SpringAiRetryAutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that every auto-configured Gemini Developer API client asks for the
 * {@code v1beta} version of the API, which the SDK no longer defaults to, when the
 * environment of the SDK names no version.
 *
 * @author Christian Tzolov
 */
class GoogleGenAiApiVersionTests {

	@Test
	void chatClient() {
		assertBetaApiVersion("spring.ai.google.genai", context -> context.getBean(Client.class),
				GoogleGenAiChatAutoConfiguration.class, SpringAiRetryAutoConfiguration.class,
				ToolCallingAutoConfiguration.class);
	}

	@Test
	void embeddingClient() {
		assertBetaApiVersion("spring.ai.google.genai.embedding",
				context -> context.getBean(GoogleGenAiEmbeddingConnectionDetails.class).getGenAiClient(),
				GoogleGenAiEmbeddingConnectionAutoConfiguration.class);
	}

	@Test
	void imageClient() {
		assertBetaApiVersion("spring.ai.google.genai",
				context -> context.getBean(GoogleGenAiImageConnectionDetails.class).getGenAiClient(),
				GoogleGenAiImageConnectionAutoConfiguration.class);
	}

	@Test
	void textToSpeechClient() {
		assertBetaApiVersion("spring.ai.google.genai",
				context -> context.getBean(GoogleGenAiTextToSpeechConnectionDetails.class).getGenAiClient(),
				GoogleGenAiTextToSpeechConnectionAutoConfiguration.class);
	}

	@Test
	void transcriptionClient() {
		assertBetaApiVersion("spring.ai.google.genai.transcription",
				context -> context.getBean(GoogleGenAiTranscriptionConnectionDetails.class).getGenAiClient(),
				GoogleGenAiTranscriptionConnectionAutoConfiguration.class);
	}

	private static void assertBetaApiVersion(String prefix, Function<AssertableApplicationContext, Client> client,
			Class<?>... autoConfigurations) {
		ApplicationContextRunner contextRunner = new ApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(autoConfigurations))
			.withPropertyValues(prefix + ".api-key=test-key");

		contextRunner.run(context -> {
			Client genAiClient = client.apply(context);
			// The environment of the SDK can turn an API-key client into a Vertex AI one,
			// or name another version.
			Assumptions.assumeThat(genAiClient.vertexAI()).isFalse();
			Assumptions.assumeThat(System.getenv("GOOGLE_GENAI_API_VERSION")).isNullOrEmpty();
			assertThat(apiVersion(genAiClient)).contains("v1beta");
		});
	}

	private static Optional<String> apiVersion(Client client) {
		ApiClient apiClient = (ApiClient) ReflectionTestUtils.getField(client, "apiClient");
		assertThat(apiClient).isNotNull();
		return apiClient.httpOptions().apiVersion();
	}

}
