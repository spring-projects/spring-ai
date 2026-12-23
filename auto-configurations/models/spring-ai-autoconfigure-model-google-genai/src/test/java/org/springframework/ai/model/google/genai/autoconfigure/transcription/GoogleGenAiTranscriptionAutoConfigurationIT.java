/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.google.genai.autoconfigure.transcription;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import org.springframework.ai.audio.transcription.AudioTranscriptionPrompt;
import org.springframework.ai.audio.transcription.AudioTranscriptionResponse;
import org.springframework.ai.google.genai.transcription.GoogleGenAiTranscriptionModel;
import org.springframework.ai.retry.autoconfigure.SpringAiRetryAutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.io.ClassPathResource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link GoogleGenAiTranscriptionAutoConfiguration}.
 *
 * <p>
 * Activated via {@code GOOGLE_CLOUD_PROJECT} (Cloud Speech-to-Text uses Application
 * Default Credentials). Tests are skipped when the environment variable is absent.
 *
 * @author Olivier Le Quellec
 * @author Christian Tzolov
 */
class GoogleGenAiTranscriptionAutoConfigurationIT {

	@Test
	@EnabledIfEnvironmentVariable(named = "GOOGLE_CLOUD_PROJECT", matches = ".+")
	void transcriptionWithVertexAi() {
		ApplicationContextRunner contextRunner = new ApplicationContextRunner()
			.withPropertyValues(
					"spring.ai.google.genai.transcription.project-id=" + System.getenv("GOOGLE_CLOUD_PROJECT"),
					"spring.ai.google.genai.transcription.model=gemini-2.5-flash",
					"spring.ai.google.genai.transcription.language-codes=en-US")
			.withConfiguration(AutoConfigurations.of(GoogleGenAiTranscriptionAutoConfiguration.class,
					GoogleGenAiTranscriptionConnectionAutoConfiguration.class, SpringAiRetryAutoConfiguration.class));

		contextRunner.run(context -> {
			GoogleGenAiTranscriptionModel transcriptionModel = context.getBean(GoogleGenAiTranscriptionModel.class);
			AudioTranscriptionResponse response = transcriptionModel
				.call(new AudioTranscriptionPrompt(new ClassPathResource("speech-mono.wav")));
			assertThat(response.getResult().getOutput()).containsIgnoringCase("fellow Americans");
		});
	}

	@Test
	void transcriptionModelActivation() {
		ApplicationContextRunner contextRunner = new ApplicationContextRunner().withPropertyValues(
				"spring.ai.google.genai.transcription.api-key=test-key",
				"spring.ai.google.genai.transcription.project-id=test-project");

		contextRunner
			.withConfiguration(AutoConfigurations.of(GoogleGenAiTranscriptionAutoConfiguration.class,
					GoogleGenAiTranscriptionConnectionAutoConfiguration.class))
			.withPropertyValues("spring.ai.model.audio.transcription=none")
			.run(context -> {
				assertThat(context.getBeansOfType(GoogleGenAiTranscriptionProperties.class)).isEmpty();
				assertThat(context.getBeansOfType(GoogleGenAiTranscriptionModel.class)).isEmpty();
			});

		contextRunner
			.withConfiguration(AutoConfigurations.of(GoogleGenAiTranscriptionAutoConfiguration.class,
					GoogleGenAiTranscriptionConnectionAutoConfiguration.class, SpringAiRetryAutoConfiguration.class))
			.withPropertyValues("spring.ai.model.audio.transcription=google-genai")
			.run(context -> {
				assertThat(context.getBeansOfType(GoogleGenAiTranscriptionProperties.class)).isNotEmpty();
				assertThat(context.getBeansOfType(GoogleGenAiTranscriptionModel.class)).isNotEmpty();
			});
	}

}
