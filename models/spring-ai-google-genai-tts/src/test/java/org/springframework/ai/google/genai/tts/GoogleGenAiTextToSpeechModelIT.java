/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.google.genai.tts;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.ai.audio.tts.TextToSpeechPrompt;
import org.springframework.ai.google.genai.tts.GoogleGenAiAudioSpeechOptions.MultiSpeakerTurn;
import org.springframework.ai.google.genai.tts.GoogleGenAiAudioSpeechOptions.SpeakerVoiceConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link GoogleGenAiTextToSpeechModel}.
 * <p>
 * Requires a {@code GOOGLE_API_KEY} environment variable with a valid Gemini Developer
 * API key. The tests are skipped when the variable is not set.
 *
 * @author Sebastien Deleuze
 */
@EnabledIfEnvironmentVariable(named = "GOOGLE_API_KEY", matches = ".+")
class GoogleGenAiTextToSpeechModelIT {

	@ParameterizedTest
	@ValueSource(strings = { GoogleGenAiAudioSpeechOptions.DEFAULT_MODEL, "gemini-3.8-flash-lite-tts",
			"gemini-2.5-flash-preview-tts" })
	void singleSpeakerWithStyle(String model) {
		byte[] audio = call(GoogleGenAiAudioSpeechOptions.builder()
			.model(model)
			.voiceName("Kore")
			.stylePrompt("Say the following in a curious way")
			.build());

		assertThat(isWav(audio)).isTrue();
		// a second header would be played as noise
		assertThat(isWav(GoogleGenAiTextToSpeechModel.toPcm(audio))).isFalse();
	}

	@ParameterizedTest
	@ValueSource(strings = { GoogleGenAiAudioSpeechOptions.DEFAULT_MODEL, "gemini-3.8-flash-lite-tts",
			"gemini-2.5-flash-preview-tts" })
	void multiSpeakerTurns(String model) {
		byte[] audio = call(GoogleGenAiAudioSpeechOptions.builder()
			.model(model)
			.speakerVoiceConfigs(
					List.of(new SpeakerVoiceConfig("Sam", "Kore"), new SpeakerVoiceConfig("Bob", "Charon")))
			.multiSpeakerTurns(List.of(new MultiSpeakerTurn("Sam", "How's it going?"),
					new MultiSpeakerTurn("Bob", "Not too bad.")))
			.build());

		assertThat(isWav(audio)).isTrue();
	}

	@Test
	@SuppressWarnings("removal")
	void pcmEncoding() {
		byte[] audio = call(GoogleGenAiAudioSpeechOptions.builder()
			.audioEncoding(GoogleGenAiAudioSpeechOptions.AudioEncoding.PCM)
			.build());

		assertThat(audio).isNotEmpty();
		assertThat(isWav(audio)).isFalse();
	}

	private static byte[] call(GoogleGenAiAudioSpeechOptions options) {
		GoogleGenAiTextToSpeechConnectionDetails connectionDetails = GoogleGenAiTextToSpeechConnectionDetails.builder()
			.apiKey(System.getenv("GOOGLE_API_KEY"))
			.build();
		return new GoogleGenAiTextToSpeechModel(connectionDetails, options)
			.call(new TextToSpeechPrompt("Hello there, my friend.", options))
			.getResult()
			.getOutput();
	}

	private static boolean isWav(byte[] audio) {
		return new String(audio, 0, 4, StandardCharsets.US_ASCII).equals("RIFF");
	}

}
