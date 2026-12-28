/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.google.genai.autoconfigure.tts;

import java.util.List;

import org.junit.jupiter.api.Test;

import org.springframework.ai.google.genai.tts.GoogleGenAiAudioSpeechOptions;
import org.springframework.ai.google.genai.tts.GoogleGenAiAudioSpeechOptions.SpeakerVoiceConfig;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for Google GenAI Gemini-TTS properties binding.
 *
 * @author Olivier Le Quellec
 */
class GoogleGenAiTextToSpeechPropertiesTests {

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withUserConfiguration(PropertiesTestConfiguration.class);

	@Test
	void connectionPropertiesBinding() {
		this.contextRunner
			.withPropertyValues("spring.ai.google.genai.project-id=test-project", "spring.ai.google.genai.location=eu",
					"spring.ai.google.genai.credentials-uri=classpath:fake-credentials.json")
			.run(context -> {
				GoogleGenAiTextToSpeechConnectionProperties props = context
					.getBean(GoogleGenAiTextToSpeechConnectionProperties.class);
				assertThat(props.getProjectId()).isEqualTo("test-project");
				assertThat(props.getLocation()).isEqualTo("eu");
				assertThat(props.getCredentialsUri()).isNotNull();
			});
	}

	@Test
	void connectionPropertiesLocationDefaultsToGlobal() {
		this.contextRunner.run(context -> {
			GoogleGenAiTextToSpeechConnectionProperties props = context
				.getBean(GoogleGenAiTextToSpeechConnectionProperties.class);
			assertThat(props.getLocation()).isEqualTo("global");
		});
	}

	@Test
	void speechPropertiesBinding() {
		this.contextRunner
			.withPropertyValues("spring.ai.google.genai.tts.model=gemini-2.5-pro-tts",
					"spring.ai.google.genai.tts.voice-name=Kore", "spring.ai.google.genai.tts.language-code=en")
			.run(context -> {
				GoogleGenAiTextToSpeechProperties props = context.getBean(GoogleGenAiTextToSpeechProperties.class);
				GoogleGenAiAudioSpeechOptions options = props.toOptions();
				assertThat(options.getModel()).isEqualTo("gemini-2.5-pro-tts");
				assertThat(options.getVoiceName()).isEqualTo("Kore");
				assertThat(options.getLanguageCode()).isEqualTo("en");
			});
	}

	@Test
	void speakerVoiceConfigsBinding() {
		this.contextRunner
			.withPropertyValues("spring.ai.google.genai.tts.speaker-voice-configs[0].speaker=Sam",
					"spring.ai.google.genai.tts.speaker-voice-configs[0].voice-name=Kore",
					"spring.ai.google.genai.tts.speaker-voice-configs[1].speaker=Bob",
					"spring.ai.google.genai.tts.speaker-voice-configs[1].voice-name=Charon")
			.run(context -> {
				GoogleGenAiTextToSpeechProperties props = context.getBean(GoogleGenAiTextToSpeechProperties.class);
				List<SpeakerVoiceConfig> speakers = props.toOptions().getSpeakerVoiceConfigs();
				assertThat(speakers).containsExactly(new SpeakerVoiceConfig("Sam", "Kore"),
						new SpeakerVoiceConfig("Bob", "Charon"));
			});
	}

	@Test
	@SuppressWarnings("removal")
	void styleTurnsAndAudioEncodingBinding() {
		this.contextRunner
			.withPropertyValues("spring.ai.google.genai.tts.style-prompt=Say the following in a curious way",
					"spring.ai.google.genai.tts.audio-encoding=PCM",
					"spring.ai.google.genai.tts.multi-speaker-turns[0].speaker=Sam",
					"spring.ai.google.genai.tts.multi-speaker-turns[0].text=How's it going?",
					"spring.ai.google.genai.tts.multi-speaker-turns[1].speaker=Bob",
					"spring.ai.google.genai.tts.multi-speaker-turns[1].text=Not too bad.")
			.run(context -> {
				GoogleGenAiTextToSpeechProperties props = context.getBean(GoogleGenAiTextToSpeechProperties.class);
				GoogleGenAiAudioSpeechOptions options = props.toOptions();
				assertThat(options.getStylePrompt()).isEqualTo("Say the following in a curious way");
				assertThat(options.getAudioEncoding()).isEqualTo(GoogleGenAiAudioSpeechOptions.AudioEncoding.PCM);
				assertThat(options.getMultiSpeakerTurns()).containsExactly(
						new GoogleGenAiAudioSpeechOptions.MultiSpeakerTurn("Sam", "How's it going?"),
						new GoogleGenAiAudioSpeechOptions.MultiSpeakerTurn("Bob", "Not too bad."));
			});
	}

	@Test
	void defaultModelBinding() {
		this.contextRunner.run(context -> {
			GoogleGenAiTextToSpeechProperties props = context.getBean(GoogleGenAiTextToSpeechProperties.class);
			assertThat(props.toOptions().getModel()).isEqualTo(GoogleGenAiAudioSpeechOptions.DEFAULT_MODEL);
		});
	}

	@Configuration
	@EnableConfigurationProperties({ GoogleGenAiTextToSpeechConnectionProperties.class,
			GoogleGenAiTextToSpeechProperties.class })
	static class PropertiesTestConfiguration {

	}

}
