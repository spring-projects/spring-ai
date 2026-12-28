/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.google.genai.tts;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;
import java.util.Optional;

import com.google.genai.Client;
import com.google.genai.Models;
import com.google.genai.types.Blob;
import com.google.genai.types.Candidate;
import com.google.genai.types.Content;
import com.google.genai.types.GenerateContentConfig;
import com.google.genai.types.GenerateContentResponse;
import com.google.genai.types.GenerateContentResponseUsageMetadata;
import com.google.genai.types.Part;
import com.google.genai.types.SpeechConfig;
import com.google.genai.types.SpeechMetadata;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

import org.springframework.ai.audio.tts.TextToSpeechOptions;
import org.springframework.ai.audio.tts.TextToSpeechPrompt;
import org.springframework.ai.audio.tts.TextToSpeechResponse;
import org.springframework.ai.google.genai.tts.GoogleGenAiAudioSpeechOptions.MultiSpeakerTurn;
import org.springframework.ai.google.genai.tts.GoogleGenAiAudioSpeechOptions.ReplicatedVoice;
import org.springframework.ai.google.genai.tts.GoogleGenAiAudioSpeechOptions.SpeakerVoiceConfig;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link GoogleGenAiTextToSpeechModel}.
 *
 * @author Olivier Le Quellec
 */
class GoogleGenAiTextToSpeechModelTests {

	private static final byte[] PCM_AUDIO = new byte[] { 1, 2, 3, 4 };

	private static final byte[] WAV_AUDIO = GoogleGenAiTextToSpeechModel.toWav(PCM_AUDIO);

	private static final List<MultiSpeakerTurn> TURNS = List.of(new MultiSpeakerTurn("Sam", "How's it going?"),
			new MultiSpeakerTurn("Bob", "Not too bad."));

	private static final List<SpeakerVoiceConfig> SPEAKERS = List.of(new SpeakerVoiceConfig("Sam", "Kore"),
			new SpeakerVoiceConfig("Bob", "Charon"));

	private static final ReplicatedVoice REPLICATED_VOICE = new ReplicatedVoice(new byte[] { 1, 2 }, null, null,
			"consent-signature");

	private Models models;

	private GoogleGenAiTextToSpeechConnectionDetails connectionDetails;

	@BeforeEach
	void setUp() {
		this.models = mock(Models.class);
		when(this.models.generateContent(anyString(), any(Content.class), any(GenerateContentConfig.class)))
			.thenReturn(audioResponse(WAV_AUDIO, "audio/wav"));
		Client client = mock(Client.class);
		ReflectionTestUtils.setField(client, "models", this.models);
		this.connectionDetails = GoogleGenAiTextToSpeechConnectionDetails.builder()
			.projectId("my-project")
			.genAiClient(client)
			.build();
	}

	private static GenerateContentResponse audioResponse(byte[] audio, String mimeType) {
		return GenerateContentResponse.builder()
			.candidates(List.of(Candidate.builder()
				.content(Content.builder()
					.parts(Part.builder().inlineData(Blob.builder().data(audio).mimeType(mimeType).build()).build())
					.build())
				.build()))
			.build();
	}

	@Test
	void singleSpeakerMapsInputAndVoice() {
		GoogleGenAiAudioSpeechOptions options = GoogleGenAiAudioSpeechOptions.builder()
			.model("gemini-3.8-flash-tts")
			.voiceName("Kore")
			.languageCode("en")
			.build();
		GoogleGenAiTextToSpeechModel model = new GoogleGenAiTextToSpeechModel(this.connectionDetails, options);

		TextToSpeechResponse response = model.call(new TextToSpeechPrompt("Hello world", options));

		// the WAV audio is returned as-is
		assertThat(response.getResult().getOutput()).isEqualTo(WAV_AUDIO);

		ArgumentCaptor<String> modelCaptor = ArgumentCaptor.forClass(String.class);
		ArgumentCaptor<Content> contentCaptor = ArgumentCaptor.forClass(Content.class);
		ArgumentCaptor<GenerateContentConfig> configCaptor = ArgumentCaptor.forClass(GenerateContentConfig.class);
		verify(this.models).generateContent(modelCaptor.capture(), contentCaptor.capture(), configCaptor.capture());

		assertThat(modelCaptor.getValue()).isEqualTo("gemini-3.8-flash-tts");
		assertThat(contentCaptor.getValue().parts().orElseThrow()).containsExactly(Part.fromText("Hello world"));

		GenerateContentConfig config = configCaptor.getValue();
		assertThat(config.responseModalities()).hasValue(List.of("AUDIO"));
		SpeechConfig speechConfig = config.speechConfig().orElseThrow();
		assertThat(speechConfig.languageCode()).hasValue("en");
		assertThat(speechConfig.voiceConfig().orElseThrow().prebuiltVoiceConfig().orElseThrow().voiceName())
			.hasValue("Kore");
		assertThat(speechConfig.multiSpeakerVoiceConfig()).isEmpty();
	}

	@Test
	void defaultVoiceIsUsedWhenUnset() {
		GoogleGenAiAudioSpeechOptions options = GoogleGenAiAudioSpeechOptions.builder()
			.model("gemini-3.8-flash-tts")
			.build();
		GoogleGenAiTextToSpeechModel model = new GoogleGenAiTextToSpeechModel(this.connectionDetails, options);

		model.call(new TextToSpeechPrompt("Hello", options));

		ArgumentCaptor<GenerateContentConfig> configCaptor = ArgumentCaptor.forClass(GenerateContentConfig.class);
		verify(this.models).generateContent(anyString(), any(Content.class), configCaptor.capture());
		assertThat(configCaptor.getValue()
			.speechConfig()
			.orElseThrow()
			.voiceConfig()
			.orElseThrow()
			.prebuiltVoiceConfig()
			.orElseThrow()
			.voiceName()).hasValue(GoogleGenAiAudioSpeechOptions.DEFAULT_VOICE);
	}

	@Test
	void replicatedVoiceIsMapped() {
		GoogleGenAiAudioSpeechOptions options = GoogleGenAiAudioSpeechOptions.builder()
			.replicatedVoice(new GoogleGenAiAudioSpeechOptions.ReplicatedVoice(new byte[] { 1 }, new byte[] { 2 }, null,
					"signature"))
			.build();
		GoogleGenAiTextToSpeechModel model = new GoogleGenAiTextToSpeechModel(this.connectionDetails, options);

		model.call(new TextToSpeechPrompt("Hello", options));

		ArgumentCaptor<GenerateContentConfig> configCaptor = ArgumentCaptor.forClass(GenerateContentConfig.class);
		verify(this.models).generateContent(anyString(), any(Content.class), configCaptor.capture());

		var replicated = configCaptor.getValue()
			.speechConfig()
			.orElseThrow()
			.voiceConfig()
			.orElseThrow()
			.replicatedVoiceConfig()
			.orElseThrow();
		assertThat(replicated.mimeType()).hasValue("audio/wav");
		assertThat(replicated.voiceSampleAudio().orElseThrow()).isEqualTo(new byte[] { 1 });
		assertThat(replicated.consentAudio().orElseThrow()).isEqualTo(new byte[] { 2 });
		assertThat(replicated.voiceConsentSignature().orElseThrow().signature()).hasValue("signature");
	}

	@Test
	void multiSpeakerMapsSpeakerVoiceConfigsAndTurns() {
		GoogleGenAiAudioSpeechOptions options = GoogleGenAiAudioSpeechOptions.builder()
			.model("gemini-3.8-flash-tts")
			.speakerVoiceConfigs(SPEAKERS)
			.multiSpeakerTurns(TURNS)
			.build();
		GoogleGenAiTextToSpeechModel model = new GoogleGenAiTextToSpeechModel(this.connectionDetails, options);

		model.call(new TextToSpeechPrompt("ignored", options));

		ArgumentCaptor<Content> contentCaptor = ArgumentCaptor.forClass(Content.class);
		ArgumentCaptor<GenerateContentConfig> configCaptor = ArgumentCaptor.forClass(GenerateContentConfig.class);
		verify(this.models).generateContent(anyString(), contentCaptor.capture(), configCaptor.capture());

		assertThat(contentCaptor.getValue().parts().orElseThrow()).containsExactly(
				part("How's it going?", SpeechMetadata.builder().speaker("Sam").build()),
				part("Not too bad.", SpeechMetadata.builder().speaker("Bob").build()));

		SpeechConfig speechConfig = configCaptor.getValue().speechConfig().orElseThrow();
		assertThat(speechConfig.voiceConfig()).isEmpty();
		var speakerConfigs = speechConfig.multiSpeakerVoiceConfig().orElseThrow().speakerVoiceConfigs().orElseThrow();
		assertThat(speakerConfigs).hasSize(2);
		assertThat(speakerConfigs.get(0).speaker()).hasValue("Sam");
		assertThat(speakerConfigs.get(0).voiceConfig().orElseThrow().prebuiltVoiceConfig().orElseThrow().voiceName())
			.hasValue("Kore");
		assertThat(speakerConfigs.get(1).speaker()).hasValue("Bob");
		assertThat(speakerConfigs.get(1).voiceConfig().orElseThrow().prebuiltVoiceConfig().orElseThrow().voiceName())
			.hasValue("Charon");
	}

	@Test
	void runtimeOptionsOverrideDefaults() {
		GoogleGenAiAudioSpeechOptions defaults = GoogleGenAiAudioSpeechOptions.builder()
			.model("gemini-3.8-flash-tts")
			.voiceName("Kore")
			.build();
		GoogleGenAiTextToSpeechModel model = new GoogleGenAiTextToSpeechModel(this.connectionDetails, defaults);

		GoogleGenAiAudioSpeechOptions runtime = GoogleGenAiAudioSpeechOptions.builder().voiceName("Leda").build();
		model.call(new TextToSpeechPrompt("Hi", runtime));

		ArgumentCaptor<String> modelCaptor = ArgumentCaptor.forClass(String.class);
		ArgumentCaptor<GenerateContentConfig> configCaptor = ArgumentCaptor.forClass(GenerateContentConfig.class);
		verify(this.models).generateContent(modelCaptor.capture(), any(Content.class), configCaptor.capture());

		// runtime voiceName overrides the default, the model falls back to the default
		assertThat(configCaptor.getValue()
			.speechConfig()
			.orElseThrow()
			.voiceConfig()
			.orElseThrow()
			.prebuiltVoiceConfig()
			.orElseThrow()
			.voiceName()).hasValue("Leda");
		assertThat(modelCaptor.getValue()).isEqualTo("gemini-3.8-flash-tts");
	}

	@Test
	@SuppressWarnings("removal")
	void defaultOptionsApplyToPromptWithoutOptions() {
		GoogleGenAiAudioSpeechOptions defaults = GoogleGenAiAudioSpeechOptions.builder()
			.model("gemini-3.8-flash-lite-tts")
			.speakerVoiceConfigs(SPEAKERS)
			.languageCode("fr")
			.stylePrompt("Say cheerfully")
			.audioEncoding(GoogleGenAiAudioSpeechOptions.AudioEncoding.PCM)
			.build();
		GoogleGenAiTextToSpeechModel model = new GoogleGenAiTextToSpeechModel(this.connectionDetails, defaults);

		assertThat(model.call("Hello")).isEqualTo(PCM_AUDIO);

		ArgumentCaptor<Content> contentCaptor = ArgumentCaptor.forClass(Content.class);
		ArgumentCaptor<GenerateContentConfig> configCaptor = ArgumentCaptor.forClass(GenerateContentConfig.class);
		verify(this.models).generateContent(eq("gemini-3.8-flash-lite-tts"), contentCaptor.capture(),
				configCaptor.capture());
		assertThat(contentCaptor.getValue().parts().orElseThrow())
			.containsExactly(part("Hello", SpeechMetadata.builder().style("Say cheerfully").build()));
		SpeechConfig speechConfig = configCaptor.getValue().speechConfig().orElseThrow();
		assertThat(speechConfig.languageCode()).hasValue("fr");
		assertThat(speechConfig.multiSpeakerVoiceConfig()).isPresent();
	}

	@Test
	void defaultReplicatedVoiceAppliesToPromptWithoutOptions() {
		GoogleGenAiAudioSpeechOptions defaults = GoogleGenAiAudioSpeechOptions.builder()
			.replicatedVoice(REPLICATED_VOICE)
			.build();

		SpeechConfig speechConfig = callAndCaptureSpeechConfig(defaults, new TextToSpeechPrompt("Hello"));

		assertThat(speechConfig.voiceConfig().orElseThrow().replicatedVoiceConfig()).isPresent();
	}

	@Test
	void portableOptionsOverrideModelAndVoiceOnly() {
		GoogleGenAiAudioSpeechOptions defaults = GoogleGenAiAudioSpeechOptions.builder()
			.model("gemini-3.8-flash-tts")
			.voiceName("Kore")
			.languageCode("fr")
			.build();
		TextToSpeechOptions options = TextToSpeechOptions.builder()
			.model("gemini-3.8-flash-lite-tts")
			.voice("Leda")
			.build();

		SpeechConfig speechConfig = callAndCaptureSpeechConfig(defaults, new TextToSpeechPrompt("Hello", options));

		verify(this.models).generateContent(eq("gemini-3.8-flash-lite-tts"), any(Content.class),
				any(GenerateContentConfig.class));
		assertThat(prebuiltVoiceName(speechConfig)).hasValue("Leda");
		assertThat(speechConfig.languageCode()).hasValue("fr");
	}

	@Test
	void requestVoiceOverridesDefaultSpeakerAndReplicatedVoices() {
		GoogleGenAiAudioSpeechOptions defaults = GoogleGenAiAudioSpeechOptions.builder()
			.replicatedVoice(REPLICATED_VOICE)
			.speakerVoiceConfigs(SPEAKERS)
			.build();
		TextToSpeechOptions options = TextToSpeechOptions.builder().voice("Leda").build();

		SpeechConfig speechConfig = callAndCaptureSpeechConfig(defaults, new TextToSpeechPrompt("Hello", options));

		assertThat(speechConfig.multiSpeakerVoiceConfig()).isEmpty();
		assertThat(prebuiltVoiceName(speechConfig)).hasValue("Leda");
	}

	@Test
	void requestReplicatedVoiceOverridesDefaultSpeakerVoices() {
		GoogleGenAiAudioSpeechOptions defaults = GoogleGenAiAudioSpeechOptions.builder()
			.speakerVoiceConfigs(SPEAKERS)
			.build();
		GoogleGenAiAudioSpeechOptions options = GoogleGenAiAudioSpeechOptions.builder()
			.replicatedVoice(REPLICATED_VOICE)
			.build();

		SpeechConfig speechConfig = callAndCaptureSpeechConfig(defaults, new TextToSpeechPrompt("Hello", options));

		assertThat(speechConfig.multiSpeakerVoiceConfig()).isEmpty();
		assertThat(speechConfig.voiceConfig().orElseThrow().replicatedVoiceConfig()).isPresent();
	}

	private SpeechConfig callAndCaptureSpeechConfig(GoogleGenAiAudioSpeechOptions defaults, TextToSpeechPrompt prompt) {
		new GoogleGenAiTextToSpeechModel(this.connectionDetails, defaults).call(prompt);

		ArgumentCaptor<GenerateContentConfig> configCaptor = ArgumentCaptor.forClass(GenerateContentConfig.class);
		verify(this.models).generateContent(anyString(), any(Content.class), configCaptor.capture());
		return configCaptor.getValue().speechConfig().orElseThrow();
	}

	private static Optional<String> prebuiltVoiceName(SpeechConfig speechConfig) {
		return speechConfig.voiceConfig().orElseThrow().prebuiltVoiceConfig().orElseThrow().voiceName();
	}

	@Test
	void emptyPromptTextIsRejected() {
		GoogleGenAiTextToSpeechModel model = new GoogleGenAiTextToSpeechModel(this.connectionDetails,
				GoogleGenAiAudioSpeechOptions.builder().voiceName("Kore").build());

		assertThatThrownBy(() -> model.call(new TextToSpeechPrompt(""))).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void responseWithoutAudioIsRejected() {
		when(this.models.generateContent(anyString(), any(Content.class), any(GenerateContentConfig.class)))
			.thenReturn(GenerateContentResponse.builder()
				.candidates(List.of(Candidate.builder()
					.content(Content.builder().parts(Part.fromText("no audio")).build())
					.build()))
				.build());
		GoogleGenAiTextToSpeechModel model = new GoogleGenAiTextToSpeechModel(this.connectionDetails,
				GoogleGenAiAudioSpeechOptions.builder().voiceName("Kore").build());

		assertThatThrownBy(() -> model.call(new TextToSpeechPrompt("Hi"))).isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("no audio data");
	}

	@Test
	void usageFallsBackToZeroWhenApiReturnsNoUsageMetadata() {
		GoogleGenAiAudioSpeechOptions options = GoogleGenAiAudioSpeechOptions.builder()
			.model("gemini-3.8-flash-tts")
			.voiceName("Kore")
			.build();
		GoogleGenAiTextToSpeechModel model = new GoogleGenAiTextToSpeechModel(this.connectionDetails, options);

		TextToSpeechResponse response = model.call(new TextToSpeechPrompt("Hello world", options));

		// Mock response has no usageMetadata; falls back to EmptyUsage (all zeros).
		assertThat(response.getMetadata().getUsage().getPromptTokens()).isEqualTo(0);
		assertThat(response.getMetadata().getUsage().getCompletionTokens()).isEqualTo(0);
		assertThat(response.getMetadata().getUsage().getTotalTokens()).isEqualTo(0);
	}

	@Test
	void usageReflectsRealTokenCountsWhenApiReturnsUsageMetadata() {
		GenerateContentResponse responseWithUsage = GenerateContentResponse.builder()
			.candidates(List.of(Candidate.builder()
				.content(Content.builder()
					.parts(Part.builder()
						.inlineData(Blob.builder().data(PCM_AUDIO).mimeType("audio/L16").build())
						.build())
					.build())
				.build()))
			.usageMetadata(GenerateContentResponseUsageMetadata.builder()
				.promptTokenCount(5)
				.candidatesTokenCount(120)
				.totalTokenCount(125)
				.build())
			.build();
		when(this.models.generateContent(anyString(), any(Content.class), any(GenerateContentConfig.class)))
			.thenReturn(responseWithUsage);

		GoogleGenAiAudioSpeechOptions options = GoogleGenAiAudioSpeechOptions.builder()
			.model("gemini-3.8-flash-tts")
			.voiceName("Kore")
			.build();
		GoogleGenAiTextToSpeechModel model = new GoogleGenAiTextToSpeechModel(this.connectionDetails, options);

		TextToSpeechResponse response = model.call(new TextToSpeechPrompt("Hello world", options));

		assertThat(response.getMetadata().getUsage().getPromptTokens()).isEqualTo(5);
		assertThat(response.getMetadata().getUsage().getCompletionTokens()).isEqualTo(120);
		assertThat(response.getMetadata().getUsage().getTotalTokens()).isEqualTo(125);
	}

	@Test
	void rawPcmResponseIsWrappedInWavHeader() {
		mockAudioResponse(PCM_AUDIO, "audio/L16");
		GoogleGenAiAudioSpeechOptions options = GoogleGenAiAudioSpeechOptions.builder()
			.model("gemini-2.5-flash-tts")
			.build();
		GoogleGenAiTextToSpeechModel model = new GoogleGenAiTextToSpeechModel(this.connectionDetails, options);

		byte[] output = model.call(new TextToSpeechPrompt("Hello", options)).getResult().getOutput();

		assertThat(output).startsWith("RIFF".getBytes()).endsWith(PCM_AUDIO).hasSize(44 + PCM_AUDIO.length);
	}

	@Test
	void pcmEncodingReturnsRawPcmResponseUnchanged() {
		mockAudioResponse(PCM_AUDIO, "audio/L16");

		assertThat(callWithPcmEncoding()).isEqualTo(PCM_AUDIO);
	}

	@Test
	void pcmEncodingRemovesWavHeader() {
		assertThat(callWithPcmEncoding()).isEqualTo(PCM_AUDIO);
	}

	@Test
	void pcmEncodingIgnoresOtherWavChunks() {
		// "LIST" chunk with an odd size and its padding byte before the "data" chunk, and
		// a trailing chunk after it
		ByteBuffer wav = ByteBuffer.allocate(WAV_AUDIO.length + 12 + 10).order(ByteOrder.LITTLE_ENDIAN);
		wav.put(WAV_AUDIO, 0, 36);
		wav.put("LIST".getBytes()).putInt(3).put(new byte[] { 9, 9, 9, 0 });
		wav.put(WAV_AUDIO, 36, WAV_AUDIO.length - 36);
		wav.put("LIST".getBytes()).putInt(2).put(new byte[] { 9, 9 });
		mockAudioResponse(wav.array(), "audio/wav");

		assertThat(callWithPcmEncoding()).isEqualTo(PCM_AUDIO);
	}

	@Test
	void pcmEncodingSupportsUnknownWavDataSize() {
		byte[] wav = WAV_AUDIO.clone();
		ByteBuffer.wrap(wav).putInt(40, 0xFFFFFFFF);
		mockAudioResponse(wav, "audio/wav");

		assertThat(callWithPcmEncoding()).isEqualTo(PCM_AUDIO);
	}

	@ParameterizedTest
	@ValueSource(strings = { "gemini-3.8-flash-tts", "gemini-3.8-flash-lite-tts", "models/gemini-3.8-flash-tts" })
	void styleIsSentAsSpeechMetadata(String modelName) {
		assertThat(callAndCaptureParts(modelName, null))
			.containsExactly(part("Hello", SpeechMetadata.builder().style("Speak in a curious way").build()));
		assertThat(callAndCaptureParts(modelName, TURNS)).containsExactly(
				part("How's it going?",
						SpeechMetadata.builder().speaker("Sam").style("Speak in a curious way").build()),
				part("Not too bad.", SpeechMetadata.builder().speaker("Bob").style("Speak in a curious way").build()));
	}

	@ParameterizedTest
	@ValueSource(strings = { "gemini-2.5-flash-tts", "gemini-2.5-flash-preview-tts", "gemini-3.1-flash-tts-preview",
			"models/gemini-2.5-flash-preview-tts" })
	void styleAndTurnsAreRenderedInTextWithoutSpeechMetadataSupport(String modelName) {
		assertThat(callAndCaptureParts(modelName, null))
			.containsExactly(Part.fromText("Speak in a curious way: Hello"));
		assertThat(callAndCaptureParts(modelName, TURNS))
			.containsExactly(Part.fromText("Speak in a curious way: Sam: How's it going?\nBob: Not too bad.\n"));
	}

	private List<Part> callAndCaptureParts(String modelName, List<MultiSpeakerTurn> turns) {
		clearInvocations(this.models);
		GoogleGenAiAudioSpeechOptions options = GoogleGenAiAudioSpeechOptions.builder()
			.model(modelName)
			.stylePrompt("Speak in a curious way")
			.multiSpeakerTurns(turns)
			.build();

		new GoogleGenAiTextToSpeechModel(this.connectionDetails, options)
			.call(new TextToSpeechPrompt("Hello", options));

		ArgumentCaptor<Content> contentCaptor = ArgumentCaptor.forClass(Content.class);
		verify(this.models).generateContent(anyString(), contentCaptor.capture(), any(GenerateContentConfig.class));
		return contentCaptor.getValue().parts().orElseThrow();
	}

	private static Part part(String text, SpeechMetadata speechMetadata) {
		return Part.builder().text(text).speechMetadata(speechMetadata).build();
	}

	@SuppressWarnings("removal")
	private byte[] callWithPcmEncoding() {
		GoogleGenAiAudioSpeechOptions options = GoogleGenAiAudioSpeechOptions.builder()
			.audioEncoding(GoogleGenAiAudioSpeechOptions.AudioEncoding.PCM)
			.build();
		GoogleGenAiTextToSpeechModel model = new GoogleGenAiTextToSpeechModel(this.connectionDetails, options);
		return model.call(new TextToSpeechPrompt("Hello", options)).getResult().getOutput();
	}

	private void mockAudioResponse(byte[] audio, String mimeType) {
		when(this.models.generateContent(anyString(), any(Content.class), any(GenerateContentConfig.class)))
			.thenReturn(audioResponse(audio, mimeType));
	}

	@Test
	void getOptionsReturnsDefaults() {
		GoogleGenAiAudioSpeechOptions defaults = GoogleGenAiAudioSpeechOptions.builder().voiceName("Kore").build();
		GoogleGenAiTextToSpeechModel model = new GoogleGenAiTextToSpeechModel(this.connectionDetails, defaults);

		assertThat(model.getOptions()).isSameAs(defaults);
	}

}
