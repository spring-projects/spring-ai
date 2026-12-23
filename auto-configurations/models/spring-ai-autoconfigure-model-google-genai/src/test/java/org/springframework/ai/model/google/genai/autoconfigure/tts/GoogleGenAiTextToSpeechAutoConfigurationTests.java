/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.google.genai.autoconfigure.tts;

import com.google.genai.Client;
import io.micrometer.observation.ObservationRegistry;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import org.springframework.ai.audio.tts.observation.TextToSpeechModelObservationConvention;
import org.springframework.ai.google.genai.tts.GoogleGenAiTextToSpeechConnectionDetails;
import org.springframework.ai.google.genai.tts.GoogleGenAiTextToSpeechModel;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link GoogleGenAiTextToSpeechAutoConfiguration}.
 *
 * @author Olivier Le Quellec
 */
class GoogleGenAiTextToSpeechAutoConfigurationTests {

	private static final GoogleGenAiTextToSpeechConnectionDetails CONNECTION_DETAILS = GoogleGenAiTextToSpeechConnectionDetails
		.builder()
		.projectId("test-project")
		.genAiClient(Mockito.mock(Client.class))
		.build();

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withBean(GoogleGenAiTextToSpeechConnectionDetails.class, () -> CONNECTION_DETAILS)
		.withConfiguration(AutoConfigurations.of(GoogleGenAiTextToSpeechAutoConfiguration.class));

	@Test
	void createsTextToSpeechModelByDefault() {
		this.contextRunner
			.run(context -> assertThat(context.getBeansOfType(GoogleGenAiTextToSpeechModel.class)).hasSize(1));
	}

	@Test
	void backsOffWhenUserSuppliesOwnModel() {
		this.contextRunner.withUserConfiguration(CustomTextToSpeechModelConfiguration.class).run(context -> {
			assertThat(context.getBeansOfType(GoogleGenAiTextToSpeechModel.class)).hasSize(1);
			assertThat(context.getBean(GoogleGenAiTextToSpeechModel.class))
				.isSameAs(CustomTextToSpeechModelConfiguration.CUSTOM_MODEL);
		});
	}

	@Test
	void disabledWhenAudioSpeechModelIsNone() {
		this.contextRunner.withPropertyValues("spring.ai.model.audio.speech=none")
			.run(context -> assertThat(context.getBeansOfType(GoogleGenAiTextToSpeechModel.class)).isEmpty());
	}

	@Test
	void enabledWhenAudioSpeechModelIsGoogleGenAi() {
		this.contextRunner.withPropertyValues("spring.ai.model.audio.speech=google-genai")
			.run(context -> assertThat(context.getBeansOfType(GoogleGenAiTextToSpeechModel.class)).hasSize(1));
	}

	@Test
	void appliesCustomObservationConventionWhenProvided() {
		TextToSpeechModelObservationConvention customConvention = Mockito
			.mock(TextToSpeechModelObservationConvention.class);

		this.contextRunner.withBean(TextToSpeechModelObservationConvention.class, () -> customConvention)
			.run(context -> {
				assertThat(context.getBeansOfType(GoogleGenAiTextToSpeechModel.class)).hasSize(1);
				assertThat(context.getBean(TextToSpeechModelObservationConvention.class)).isSameAs(customConvention);
			});
	}

	@Test
	void usesCustomObservationRegistryWhenProvided() {
		ObservationRegistry customRegistry = ObservationRegistry.create();

		this.contextRunner.withBean(ObservationRegistry.class, () -> customRegistry)
			.run(context -> assertThat(context.getBeansOfType(GoogleGenAiTextToSpeechModel.class)).hasSize(1));
	}

	@Configuration(proxyBeanMethods = false)
	static class CustomTextToSpeechModelConfiguration {

		static final GoogleGenAiTextToSpeechModel CUSTOM_MODEL = Mockito.mock(GoogleGenAiTextToSpeechModel.class);

		@Bean
		GoogleGenAiTextToSpeechModel googleGenAiTextToSpeechModel() {
			return CUSTOM_MODEL;
		}

	}

}
