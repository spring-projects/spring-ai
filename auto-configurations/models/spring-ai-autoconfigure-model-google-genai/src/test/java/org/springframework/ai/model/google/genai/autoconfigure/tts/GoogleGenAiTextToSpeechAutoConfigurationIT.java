/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.google.genai.autoconfigure.tts;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import org.springframework.ai.audio.tts.TextToSpeechPrompt;
import org.springframework.ai.audio.tts.TextToSpeechResponse;
import org.springframework.ai.google.genai.tts.GoogleGenAiTextToSpeechModel;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link GoogleGenAiTextToSpeechAutoConfiguration}.
 *
 * <p>
 * Activated via {@code GOOGLE_CLOUD_PROJECT} (Cloud Text-to-Speech uses Application
 * Default Credentials). Tests are skipped when the environment variable is absent.
 *
 * @author Olivier Le Quellec
 */
class GoogleGenAiTextToSpeechAutoConfigurationIT {

	@Test
	@EnabledIfEnvironmentVariable(named = "GOOGLE_CLOUD_PROJECT", matches = ".+")
	void speechWithGeminiTts() {
		ApplicationContextRunner contextRunner = new ApplicationContextRunner()
			.withPropertyValues("spring.ai.google.genai.project-id=" + System.getenv("GOOGLE_CLOUD_PROJECT"),
					"spring.ai.google.genai.tts.model=gemini-2.5-flash-tts",
					"spring.ai.google.genai.tts.voice-name=Kore", "spring.ai.google.genai.tts.language-code=en-us")
			.withConfiguration(AutoConfigurations.of(GoogleGenAiTextToSpeechAutoConfiguration.class,
					GoogleGenAiTextToSpeechConnectionAutoConfiguration.class));

		contextRunner.run(context -> {
			GoogleGenAiTextToSpeechModel speechModel = context.getBean(GoogleGenAiTextToSpeechModel.class);
			TextToSpeechResponse response = speechModel
				.call(new TextToSpeechPrompt("Hello from Spring AI and Gemini text to speech."));
			assertThat(response.getResults()).isNotEmpty();
			assertThat(response.getResult().getOutput()).isNotEmpty();
		});
	}

}
