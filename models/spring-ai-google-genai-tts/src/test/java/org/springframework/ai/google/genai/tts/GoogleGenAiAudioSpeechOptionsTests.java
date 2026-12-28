/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.google.genai.tts;

import java.util.List;

import org.junit.jupiter.api.Test;

import org.springframework.ai.google.genai.tts.GoogleGenAiAudioSpeechOptions.ReplicatedVoice;
import org.springframework.ai.google.genai.tts.GoogleGenAiAudioSpeechOptions.SpeakerVoiceConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link GoogleGenAiAudioSpeechOptions}.
 *
 * @author Olivier Le Quellec
 */
class GoogleGenAiAudioSpeechOptionsTests {

	@Test
	void builderSetsAllProperties() {
		List<SpeakerVoiceConfig> speakers = List.of(new SpeakerVoiceConfig("Sam", "Kore"),
				new SpeakerVoiceConfig("Bob", "Charon"));
		ReplicatedVoice replicatedVoice = new ReplicatedVoice(new byte[] { 1, 2 }, new byte[] { 3, 4 }, "audio/wav",
				"consent-signature");

		GoogleGenAiAudioSpeechOptions options = GoogleGenAiAudioSpeechOptions.builder()
			.model("gemini-2.5-pro-tts")
			.voiceName("Kore")
			.replicatedVoice(replicatedVoice)
			.languageCode("en")
			.speakerVoiceConfigs(speakers)
			.build();

		assertThat(options.getModel()).isEqualTo("gemini-2.5-pro-tts");
		assertThat(options.getVoiceName()).isEqualTo("Kore");
		assertThat(options.getVoice()).isEqualTo("Kore");
		assertThat(options.getReplicatedVoice()).isEqualTo(replicatedVoice);
		assertThat(options.getLanguageCode()).isEqualTo("en");
		assertThat(options.getSpeakerVoiceConfigs()).isEqualTo(speakers);
		assertThat(options.getFormat()).isEqualTo("wav");
	}

	@Test
	@SuppressWarnings("removal")
	void builderSetsStyleTurnsAndAudioEncoding() {
		List<GoogleGenAiAudioSpeechOptions.MultiSpeakerTurn> turns = List
			.of(new GoogleGenAiAudioSpeechOptions.MultiSpeakerTurn("Sam", "Hi"));

		GoogleGenAiAudioSpeechOptions options = GoogleGenAiAudioSpeechOptions.builder()
			.stylePrompt("Say the following in a curious way")
			.multiSpeakerTurns(turns)
			.audioEncoding(GoogleGenAiAudioSpeechOptions.AudioEncoding.PCM)
			.build();

		assertThat(options.getStylePrompt()).isEqualTo("Say the following in a curious way");
		assertThat(options.getMultiSpeakerTurns()).isEqualTo(turns);
		assertThat(options.getAudioEncoding()).isEqualTo(GoogleGenAiAudioSpeechOptions.AudioEncoding.PCM);
		assertThat(options.getFormat()).isEqualTo("PCM");
		assertThat(GoogleGenAiAudioSpeechOptions.DEFAULT_AUDIO_ENCODING)
			.isEqualTo(GoogleGenAiAudioSpeechOptions.AudioEncoding.LINEAR16);
	}

	@Test
	void replicatedVoiceRequiresSampleAudio() {
		assertThatThrownBy(() -> new ReplicatedVoice(null, null, null, null)).isInstanceOf(NullPointerException.class)
			.hasMessageContaining("voiceSampleAudio");
	}

	@Test
	void unsupportedPortableOptionsReturnNull() {
		GoogleGenAiAudioSpeechOptions options = GoogleGenAiAudioSpeechOptions.builder().voiceName("Kore").build();

		assertThat(options.getSpeed()).isNull();
	}

	@Test
	void defaultConstants() {
		assertThat(GoogleGenAiAudioSpeechOptions.DEFAULT_MODEL).isEqualTo("gemini-3.8-flash-tts");
		assertThat(GoogleGenAiAudioSpeechOptions.DEFAULT_VOICE).isEqualTo("Kore");
		assertThat(GoogleGenAiAudioSpeechOptions.OUTPUT_SAMPLE_RATE_HERTZ).isEqualTo(24000);
	}

	@Test
	void equalsAndHashCode() {
		GoogleGenAiAudioSpeechOptions first = GoogleGenAiAudioSpeechOptions.builder()
			.model("gemini-3.8-flash-tts")
			.voiceName("Kore")
			.build();
		GoogleGenAiAudioSpeechOptions second = GoogleGenAiAudioSpeechOptions.builder()
			.model("gemini-3.8-flash-tts")
			.voiceName("Kore")
			.build();
		GoogleGenAiAudioSpeechOptions different = GoogleGenAiAudioSpeechOptions.builder()
			.model("gemini-3.8-flash-tts")
			.voiceName("Leda")
			.build();

		assertThat(first).isEqualTo(second).hasSameHashCodeAs(second);
		assertThat(first).isNotEqualTo(different);
	}

}
