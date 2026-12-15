/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.google.genai.autoconfigure.transcription;

import org.junit.jupiter.api.Test;

import org.springframework.ai.google.genai.transcription.GoogleGenAiTranscriptionConnectionDetails;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link GoogleGenAiTranscriptionConnectionAutoConfiguration}.
 *
 * @author Olivier Le Quellec
 */
class GoogleGenAiTranscriptionConnectionAutoConfigurationTests {

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withConfiguration(AutoConfigurations.of(GoogleGenAiTranscriptionConnectionAutoConfiguration.class));

	@Test
	void apiKeyOnlyConfiguresGeminiDeveloperApiMode() {
		this.contextRunner.withPropertyValues("spring.ai.google.genai.transcription.api-key=test-key").run(context -> {
			GoogleGenAiTranscriptionConnectionDetails details = context
				.getBean(GoogleGenAiTranscriptionConnectionDetails.class);
			assertThat(details.getGenAiClient()).isNotNull();
		});
	}

	@Test
	void projectAndCredentialsUriConfigureVertexAiConnection() {
		this.contextRunner
			.withPropertyValues("spring.ai.google.genai.transcription.project-id=test-project",
					"spring.ai.google.genai.transcription.location=us",
					"spring.ai.google.genai.transcription.credentials-uri=classpath:fake-credentials.json")
			.run(context -> {
				GoogleGenAiTranscriptionConnectionDetails details = context
					.getBean(GoogleGenAiTranscriptionConnectionDetails.class);
				assertThat(details.getGenAiClient()).isNotNull();
			});
	}

	@Test
	void explicitVertexAiModeIsHonored() {
		this.contextRunner
			.withPropertyValues("spring.ai.google.genai.transcription.vertex-ai=true",
					"spring.ai.google.genai.transcription.project-id=test-project",
					"spring.ai.google.genai.transcription.location=us-central1",
					"spring.ai.google.genai.transcription.credentials-uri=classpath:fake-credentials.json")
			.run(context -> {
				GoogleGenAiTranscriptionConnectionDetails details = context
					.getBean(GoogleGenAiTranscriptionConnectionDetails.class);
				assertThat(details.getGenAiClient()).isNotNull();
			});
	}

	@Test
	void explicitVertexAiModeWithBothApiKeyAndVertexConfigUsesVertexAi() {
		// Covers the ambiguity-guard "info" logging branch: both api-key and vertex
		// config present, vertex-ai explicitly enabled -> vertex wins.
		this.contextRunner
			.withPropertyValues("spring.ai.google.genai.transcription.vertex-ai=true",
					"spring.ai.google.genai.transcription.api-key=test-key",
					"spring.ai.google.genai.transcription.project-id=test-project",
					"spring.ai.google.genai.transcription.location=us-central1",
					"spring.ai.google.genai.transcription.credentials-uri=classpath:fake-credentials.json")
			.run(context -> {
				GoogleGenAiTranscriptionConnectionDetails details = context
					.getBean(GoogleGenAiTranscriptionConnectionDetails.class);
				assertThat(details.getGenAiClient()).isNotNull();
			});
	}

	@Test
	void bothApiKeyAndVertexConfigWithoutExplicitVertexAiDefaultsToApiKey() {
		// Covers the ambiguity-guard "warn" logging branch: both api-key and vertex
		// config present, vertex-ai not explicitly enabled -> api key wins.
		this.contextRunner
			.withPropertyValues("spring.ai.google.genai.transcription.api-key=test-key",
					"spring.ai.google.genai.transcription.project-id=test-project",
					"spring.ai.google.genai.transcription.location=us-central1")
			.run(context -> {
				GoogleGenAiTranscriptionConnectionDetails details = context
					.getBean(GoogleGenAiTranscriptionConnectionDetails.class);
				assertThat(details.getGenAiClient()).isNotNull();
			});
	}

	@Test
	void explicitVertexAiModeWithoutProjectFails() {
		this.contextRunner.withPropertyValues("spring.ai.google.genai.transcription.vertex-ai=true").run(context -> {
			assertThat(context).hasFailed();
			assertThat(context.getStartupFailure()).rootCause()
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("Vertex AI mode requires both 'project-id' and 'location'");
		});
	}

	@Test
	void incompleteConfigurationFails() {
		this.contextRunner.run(context -> {
			assertThat(context).hasFailed();
			assertThat(context.getStartupFailure()).rootCause()
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("Incomplete Google GenAI configuration");
		});
	}

}
