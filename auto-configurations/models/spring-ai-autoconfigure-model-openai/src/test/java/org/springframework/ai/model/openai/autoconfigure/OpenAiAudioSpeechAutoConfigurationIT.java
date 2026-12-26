/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.openai.autoconfigure;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import org.springframework.ai.openai.OpenAiAudioSpeechModel;
import org.springframework.ai.openai.OpenAiAudioSpeechOptions;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for OpenAiAudioSpeechAutoConfiguration.
 *
 * @author Ilayaperumal Gopinathan
 * @author Sebastien Deleuze
 */
@EnabledIfEnvironmentVariable(named = "OPENAI_API_KEY", matches = ".+")
class OpenAiAudioSpeechAutoConfigurationIT {

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withConfiguration(AutoConfigurations.of(OpenAiAudioSpeechAutoConfiguration.class))
		.withPropertyValues("spring.ai.model.audio.speech=openai",
				"spring.ai.openai.api-key=" + System.getenv("OPENAI_API_KEY"));

	@Test
	void autoConfigurationEnabled() {
		this.contextRunner.run(context -> {
			assertThat(context).hasSingleBean(OpenAiAudioSpeechModel.class);
			OpenAiAudioSpeechModel model = context.getBean(OpenAiAudioSpeechModel.class);
			assertThat(model).isNotNull();
			assertThat(model.getOptions()).isNotNull();
		});
	}

	@Test
	void autoConfigurationDisabled() {
		new ApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(OpenAiAudioSpeechAutoConfiguration.class))
			.withPropertyValues("spring.ai.model.audio.speech=other")
			.run(context -> assertThat(context).doesNotHaveBean(OpenAiAudioSpeechModel.class));
	}

	@Test
	void defaultPropertiesApplied() {
		this.contextRunner.run(context -> {
			OpenAiAudioSpeechModel model = context.getBean(OpenAiAudioSpeechModel.class);
			OpenAiAudioSpeechOptions options = (OpenAiAudioSpeechOptions) model.getOptions();
			assertThat(options.getModel()).isEqualTo("gpt-4o-mini-tts");
			assertThat(options.getVoice()).isEqualTo("alloy");
			assertThat(options.getResponseFormat()).isEqualTo("mp3");
			assertThat(options.getSpeed()).isEqualTo(1.0);
		});
	}

	@Test
	void customPropertiesApplied() {
		this.contextRunner
			.withPropertyValues("spring.ai.openai.audio.speech.options.model=tts-1-hd",
					"spring.ai.openai.audio.speech.options.voice=nova",
					"spring.ai.openai.audio.speech.options.response-format=opus",
					"spring.ai.openai.audio.speech.options.speed=1.5")
			.run(context -> {
				OpenAiAudioSpeechModel model = context.getBean(OpenAiAudioSpeechModel.class);
				OpenAiAudioSpeechOptions options = (OpenAiAudioSpeechOptions) model.getOptions();
				assertThat(options.getModel()).isEqualTo("tts-1-hd");
				assertThat(options.getVoice()).isEqualTo("nova");
				assertThat(options.getResponseFormat()).isEqualTo("opus");
				assertThat(options.getSpeed()).isEqualTo(1.5);
			});
	}

}
