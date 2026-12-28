/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.google.genai.tts;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import com.google.genai.types.Content;
import com.google.genai.types.GenerateContentConfig;
import com.google.genai.types.GenerateContentResponse;
import com.google.genai.types.Part;
import com.google.genai.types.PrebuiltVoiceConfig;
import com.google.genai.types.ReplicatedVoiceConfig;
import com.google.genai.types.SpeechConfig;
import com.google.genai.types.SpeechMetadata;
import com.google.genai.types.VoiceConfig;
import com.google.genai.types.VoiceConsentSignature;
import io.micrometer.observation.ObservationRegistry;
import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;

import org.springframework.ai.audio.tts.Speech;
import org.springframework.ai.audio.tts.TextToSpeechModel;
import org.springframework.ai.audio.tts.TextToSpeechOptions;
import org.springframework.ai.audio.tts.TextToSpeechPrompt;
import org.springframework.ai.audio.tts.TextToSpeechResponse;
import org.springframework.ai.audio.tts.TextToSpeechResponseMetadata;
import org.springframework.ai.audio.tts.observation.DefaultTextToSpeechModelObservationConvention;
import org.springframework.ai.audio.tts.observation.TextToSpeechModelObservationContext;
import org.springframework.ai.audio.tts.observation.TextToSpeechModelObservationConvention;
import org.springframework.ai.audio.tts.observation.TextToSpeechModelObservationDocumentation;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.model.ModelOptionsUtils;
import org.springframework.ai.observation.conventions.AiProvider;
import org.springframework.ai.retry.RetryUtils;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.util.Assert;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

/**
 * Implementation of the {@link TextToSpeechModel} interface for Google Gemini-TTS, backed
 * by the Google GenAI SDK ({@code com.google.genai}).
 *
 * @author Olivier Le Quellec
 * @since 2.1.0
 */
public class GoogleGenAiTextToSpeechModel implements TextToSpeechModel {

	private static final TextToSpeechModelObservationConvention DEFAULT_OBSERVATION_CONVENTION = new DefaultTextToSpeechModelObservationConvention();

	private static final String AUDIO_RESPONSE_MODALITY = "AUDIO";

	private static final String REPLICATED_VOICE_DEFAULT_MIME_TYPE = "audio/wav";

	/**
	 * Prefixes of the models that do not support speech metadata, for which the style
	 * prompt and the speakers of the turns are rendered in the text.
	 */
	private static final List<String> TEXT_STEERED_MODEL_PREFIXES = List.of("gemini-2.5-", "gemini-3.1-");

	private static final int RIFF_HEADER_SIZE = 12;

	private static final int CHUNK_HEADER_SIZE = 8;

	private final GoogleGenAiTextToSpeechConnectionDetails connectionDetails;

	private final GoogleGenAiAudioSpeechOptions defaultOptions;

	private final RetryTemplate retryTemplate;

	private final ObservationRegistry observationRegistry;

	private TextToSpeechModelObservationConvention observationConvention = DEFAULT_OBSERVATION_CONVENTION;

	public GoogleGenAiTextToSpeechModel(GoogleGenAiTextToSpeechConnectionDetails connectionDetails,
			GoogleGenAiAudioSpeechOptions defaultOptions) {
		this(connectionDetails, defaultOptions, RetryUtils.DEFAULT_RETRY_TEMPLATE);
	}

	public GoogleGenAiTextToSpeechModel(GoogleGenAiTextToSpeechConnectionDetails connectionDetails,
			GoogleGenAiAudioSpeechOptions defaultOptions, RetryTemplate retryTemplate) {
		this(connectionDetails, defaultOptions, retryTemplate, ObservationRegistry.NOOP);
	}

	public GoogleGenAiTextToSpeechModel(GoogleGenAiTextToSpeechConnectionDetails connectionDetails,
			GoogleGenAiAudioSpeechOptions defaultOptions, RetryTemplate retryTemplate,
			ObservationRegistry observationRegistry) {
		Assert.notNull(connectionDetails, "connectionDetails must not be null");
		Assert.notNull(defaultOptions, "defaultOptions must not be null");
		Assert.notNull(retryTemplate, "retryTemplate must not be null");
		Assert.notNull(observationRegistry, "observationRegistry must not be null");
		this.connectionDetails = connectionDetails;
		this.defaultOptions = defaultOptions;
		this.retryTemplate = retryTemplate;
		this.observationRegistry = observationRegistry;
	}

	public static Builder builder() {
		return new Builder();
	}

	@Override
	@SuppressWarnings("removal")
	public TextToSpeechResponse call(TextToSpeechPrompt prompt) {
		final TextToSpeechPrompt textToSpeechPrompt = buildTextToSpeechPrompt(prompt);

		final TextToSpeechModelObservationContext observationContext = TextToSpeechModelObservationContext.builder()
			.prompt(textToSpeechPrompt)
			.provider(AiProvider.GOOGLE_GENAI_AI.value())
			.build();

		return TextToSpeechModelObservationDocumentation.TEXT_TO_SPEECH_MODEL_OPERATION
			.observation(this.observationConvention, DEFAULT_OBSERVATION_CONVENTION, () -> observationContext,
					this.observationRegistry)
			.observe(() -> {
				final GoogleGenAiAudioSpeechOptions options = (GoogleGenAiAudioSpeechOptions) textToSpeechPrompt
					.getOptions();
				Assert.notNull(options, "Options must not be null");

				final String text = textToSpeechPrompt.getInstructions().getText();
				Assert.hasText(text, "TextToSpeechPrompt must contain non-empty text");

				final String model = StringUtils.hasText(options.getModel()) ? options.getModel()
						: GoogleGenAiAudioSpeechOptions.DEFAULT_MODEL;

				final Content content = buildContent(model, text, options);
				final GenerateContentConfig config = createGenerateContentConfig(options);

				final GenerateContentResponse response = RetryUtils.execute(this.retryTemplate,
						() -> this.connectionDetails.getGenAiClient().models.generateContent(model, content, config));

				final byte[] audio = extractAudio(response);
				final byte[] audioContent = (options
					.getAudioEncoding() == GoogleGenAiAudioSpeechOptions.AudioEncoding.PCM) ? toPcm(audio)
							: toWav(audio);

				final TextToSpeechResponseMetadata metadata = new TextToSpeechResponseMetadata();
				response.usageMetadata()
					.ifPresent(usage -> metadata.setUsage(new DefaultUsage(usage.promptTokenCount().orElse(0),
							usage.candidatesTokenCount().orElse(0))));

				final TextToSpeechResponse textToSpeechResponse = new TextToSpeechResponse(
						List.of(new Speech(audioContent)), metadata);

				observationContext.setResponse(textToSpeechResponse);

				return textToSpeechResponse;
			});
	}

	public void setObservationConvention(@Nullable TextToSpeechModelObservationConvention observationConvention) {
		Assert.notNull(observationConvention, "observationConvention cannot be null");
		this.observationConvention = observationConvention;
	}

	/**
	 * The Google GenAI SDK returns the full audio blob in a single response; true chunked
	 * streaming is not supported by the Gemini-TTS API. This method wraps {@link #call}
	 * in a single-element {@link Flux} for interface compatibility.
	 */
	@Override
	public Flux<TextToSpeechResponse> stream(TextToSpeechPrompt prompt) {
		return Flux.just(call(prompt));
	}

	private static byte[] extractAudio(GenerateContentResponse response) {
		return response.candidates()
			.flatMap(candidates -> candidates.stream().findFirst())
			.flatMap(candidate -> candidate.content())
			.flatMap(content -> content.parts())
			.flatMap(parts -> parts.stream().filter(part -> part.inlineData().isPresent()).findFirst())
			.flatMap(part -> part.inlineData())
			.flatMap(blob -> blob.data())
			.orElseThrow(() -> new IllegalStateException("Gemini-TTS response contains no audio data"));
	}

	private static Content buildContent(String model, String text, GoogleGenAiAudioSpeechOptions options) {
		if (!supportsSpeechMetadata(model)) {
			return Content.fromParts(Part.fromText(buildInputText(text, options)));
		}
		if (!CollectionUtils.isEmpty(options.getMultiSpeakerTurns())) {
			return Content.fromParts(options.getMultiSpeakerTurns()
				.stream()
				.map(turn -> createPart(turn.text(), turn.speaker(), options.getStylePrompt()))
				.toArray(Part[]::new));
		}
		return Content.fromParts(createPart(text, null, options.getStylePrompt()));
	}

	private static boolean supportsSpeechMetadata(String model) {
		// The model can be a resource name such as models/gemini-3.8-flash-tts
		final String modelName = model.substring(model.lastIndexOf('/') + 1);
		return TEXT_STEERED_MODEL_PREFIXES.stream().noneMatch(modelName::startsWith);
	}

	private static Part createPart(String text, @Nullable String speaker, @Nullable String style) {
		final Part.Builder builder = Part.builder().text(text);
		if (StringUtils.hasText(speaker) || StringUtils.hasText(style)) {
			final SpeechMetadata.Builder speechMetadataBuilder = SpeechMetadata.builder();
			if (StringUtils.hasText(speaker)) {
				speechMetadataBuilder.speaker(speaker);
			}
			if (StringUtils.hasText(style)) {
				speechMetadataBuilder.style(style);
			}
			builder.speechMetadata(speechMetadataBuilder.build());
		}
		return builder.build();
	}

	private static String buildInputText(String text, GoogleGenAiAudioSpeechOptions options) {
		final StringBuilder builder = new StringBuilder();
		if (StringUtils.hasText(options.getStylePrompt())) {
			builder.append(options.getStylePrompt()).append(": ");
		}
		if (!CollectionUtils.isEmpty(options.getMultiSpeakerTurns())) {
			options.getMultiSpeakerTurns()
				.forEach(turn -> builder.append(turn.speaker()).append(": ").append(turn.text()).append('\n'));
		}
		else {
			builder.append(text);
		}
		return builder.toString();
	}

	private GenerateContentConfig createGenerateContentConfig(GoogleGenAiAudioSpeechOptions options) {
		final SpeechConfig.Builder speechConfigBuilder = SpeechConfig.builder();
		if (StringUtils.hasText(options.getLanguageCode())) {
			speechConfigBuilder.languageCode(options.getLanguageCode());
		}
		if (!CollectionUtils.isEmpty(options.getSpeakerVoiceConfigs())) {
			speechConfigBuilder.multiSpeakerVoiceConfig(com.google.genai.types.MultiSpeakerVoiceConfig.builder()
				.speakerVoiceConfigs(options.getSpeakerVoiceConfigs()
					.stream()
					.map(config -> com.google.genai.types.SpeakerVoiceConfig.builder()
						.speaker(config.speaker())
						.voiceConfig(createPrebuiltVoiceConfig(config.voiceName()))
						.build())
					.toList()));
		}
		else if (Objects.nonNull(options.getReplicatedVoice())) {
			speechConfigBuilder.voiceConfig(VoiceConfig.builder()
				.replicatedVoiceConfig(createReplicatedVoiceConfig(options.getReplicatedVoice())));
		}
		else {
			final String voiceName = StringUtils.hasText(options.getVoiceName()) ? options.getVoiceName()
					: GoogleGenAiAudioSpeechOptions.DEFAULT_VOICE;
			speechConfigBuilder.voiceConfig(createPrebuiltVoiceConfig(voiceName));
		}
		return GenerateContentConfig.builder()
			.responseModalities(AUDIO_RESPONSE_MODALITY)
			.speechConfig(speechConfigBuilder)
			.build();
	}

	private static VoiceConfig createPrebuiltVoiceConfig(String voiceName) {
		return VoiceConfig.builder()
			.prebuiltVoiceConfig(PrebuiltVoiceConfig.builder().voiceName(voiceName).build())
			.build();
	}

	private static ReplicatedVoiceConfig createReplicatedVoiceConfig(
			GoogleGenAiAudioSpeechOptions.ReplicatedVoice replicatedVoice) {
		final ReplicatedVoiceConfig.Builder builder = ReplicatedVoiceConfig.builder()
			.mimeType(StringUtils.hasText(replicatedVoice.mimeType()) ? replicatedVoice.mimeType()
					: REPLICATED_VOICE_DEFAULT_MIME_TYPE)
			.voiceSampleAudio(replicatedVoice.voiceSampleAudio());
		if (Objects.nonNull(replicatedVoice.consentAudio())) {
			builder.consentAudio(replicatedVoice.consentAudio());
		}
		if (StringUtils.hasText(replicatedVoice.consentSignature())) {
			builder.voiceConsentSignature(
					VoiceConsentSignature.builder().signature(replicatedVoice.consentSignature()).build());
		}
		return builder.build();
	}

	/**
	 * Whether the audio already comes with a WAV (RIFF) header, as returned by the Gemini
	 * 3.8 models. The Gemini 2.5 models return raw PCM audio.
	 */
	private static boolean isWav(byte[] audio) {
		return audio.length >= RIFF_HEADER_SIZE && "RIFF".equals(chunkId(audio, 0)) && "WAVE".equals(chunkId(audio, 8));
	}

	private static String chunkId(byte[] audio, int offset) {
		return new String(audio, offset, 4, StandardCharsets.US_ASCII);
	}

	/**
	 * Returns the content of the {@code data} chunk of WAV audio, or the audio unchanged
	 * if it is already raw PCM.
	 * @param audio the WAV or raw PCM audio
	 * @return the raw PCM audio
	 */
	static byte[] toPcm(byte[] audio) {
		if (!isWav(audio)) {
			return audio;
		}
		final ByteBuffer buffer = ByteBuffer.wrap(audio).order(ByteOrder.LITTLE_ENDIAN);
		long offset = RIFF_HEADER_SIZE;
		while (offset + CHUNK_HEADER_SIZE <= audio.length) {
			final int chunkOffset = (int) offset;
			final long chunkSize = Integer.toUnsignedLong(buffer.getInt(chunkOffset + 4));
			final int dataOffset = chunkOffset + CHUNK_HEADER_SIZE;
			if ("data".equals(chunkId(audio, chunkOffset))) {
				return Arrays.copyOfRange(audio, dataOffset, (int) Math.min(dataOffset + chunkSize, audio.length));
			}
			// chunks are padded to an even size
			offset = dataOffset + chunkSize + (chunkSize % 2);
		}
		throw new IllegalStateException("Gemini-TTS WAV audio contains no data chunk");
	}

	/**
	 * Wraps 24 kHz, 16-bit, mono PCM data in a WAV (RIFF) header, or returns the audio
	 * unchanged if it already has one.
	 * @param pcm the raw PCM or WAV audio
	 * @return the WAV-encoded audio
	 */
	static byte[] toWav(byte[] pcm) {
		if (isWav(pcm)) {
			return pcm;
		}
		try {
			final ByteArrayOutputStream out = new ByteArrayOutputStream(44 + pcm.length);
			out.write("RIFF".getBytes(StandardCharsets.US_ASCII));
			out.write(intToLittleEndian(36 + pcm.length));
			out.write("WAVE".getBytes(StandardCharsets.US_ASCII));
			out.write("fmt ".getBytes(StandardCharsets.US_ASCII));
			out.write(intToLittleEndian(16)); // PCM header size
			out.write(shortToLittleEndian((short) 1)); // PCM format
			out.write(shortToLittleEndian((short) 1)); // mono
			out.write(intToLittleEndian(GoogleGenAiAudioSpeechOptions.OUTPUT_SAMPLE_RATE_HERTZ));
			out.write(intToLittleEndian(GoogleGenAiAudioSpeechOptions.OUTPUT_SAMPLE_RATE_HERTZ * 2)); // byte
																										// rate
			out.write(shortToLittleEndian((short) 2)); // block align
			out.write(shortToLittleEndian((short) 16)); // bits per sample
			out.write("data".getBytes(StandardCharsets.US_ASCII));
			out.write(intToLittleEndian(pcm.length));
			out.write(pcm);
			return out.toByteArray();
		}
		catch (IOException exception) {
			throw new UncheckedIOException("Failed to wrap PCM audio in a WAV header", exception);
		}
	}

	private static byte[] intToLittleEndian(int value) {
		return ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(value).array();
	}

	private static byte[] shortToLittleEndian(short value) {
		return ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(value).array();
	}

	private TextToSpeechPrompt buildTextToSpeechPrompt(TextToSpeechPrompt textToSpeechPrompt) {
		final TextToSpeechOptions requestOptions = textToSpeechPrompt.getOptions();
		final GoogleGenAiAudioSpeechOptions mergedOptions = Objects.nonNull(requestOptions)
				? mergeWithDefaultOptions(requestOptions) : this.defaultOptions;
		return new TextToSpeechPrompt(textToSpeechPrompt.getInstructions(), mergedOptions);
	}

	@SuppressWarnings("removal")
	private GoogleGenAiAudioSpeechOptions mergeWithDefaultOptions(TextToSpeechOptions requestOptions) {
		final GoogleGenAiAudioSpeechOptions options = (requestOptions instanceof GoogleGenAiAudioSpeechOptions googleOptions)
				? googleOptions
				: GoogleGenAiAudioSpeechOptions.builder()
					.model(requestOptions.getModel())
					.voiceName(requestOptions.getVoice())
					.build();

		// The speaker voices take precedence over the replicated voice, which takes
		// precedence over the prebuilt one, so ignore the default ones that would
		// otherwise replace the voice of the request
		final boolean hasVoiceName = StringUtils.hasText(options.getVoiceName());
		final boolean hasVoice = hasVoiceName || Objects.nonNull(options.getReplicatedVoice());

		return GoogleGenAiAudioSpeechOptions.builder()
			.model(ModelOptionsUtils.mergeOption(options.getModel(), this.defaultOptions.getModel()))
			.voiceName(ModelOptionsUtils.mergeOption(options.getVoiceName(), this.defaultOptions.getVoiceName()))
			.replicatedVoice(ModelOptionsUtils.mergeOption(options.getReplicatedVoice(),
					hasVoiceName ? null : this.defaultOptions.getReplicatedVoice()))
			.languageCode(
					ModelOptionsUtils.mergeOption(options.getLanguageCode(), this.defaultOptions.getLanguageCode()))
			.stylePrompt(ModelOptionsUtils.mergeOption(options.getStylePrompt(), this.defaultOptions.getStylePrompt()))
			.speakerVoiceConfigs(ModelOptionsUtils.mergeOption(options.getSpeakerVoiceConfigs(),
					hasVoice ? null : this.defaultOptions.getSpeakerVoiceConfigs()))
			.multiSpeakerTurns(ModelOptionsUtils.mergeOption(options.getMultiSpeakerTurns(),
					this.defaultOptions.getMultiSpeakerTurns()))
			.audioEncoding(
					ModelOptionsUtils.mergeOption(options.getAudioEncoding(), this.defaultOptions.getAudioEncoding()))
			.build();
	}

	@Override
	public GoogleGenAiAudioSpeechOptions getOptions() {
		return this.defaultOptions;
	}

	/**
	 * @deprecated use {@link #getOptions()} instead.
	 */
	@Deprecated(forRemoval = true)
	@Override
	@SuppressWarnings("removal")
	public GoogleGenAiAudioSpeechOptions getDefaultOptions() {
		return this.defaultOptions;
	}

	public static final class Builder {

		private @Nullable GoogleGenAiTextToSpeechConnectionDetails connectionDetails;

		private GoogleGenAiAudioSpeechOptions options = GoogleGenAiAudioSpeechOptions.builder()
			.model(GoogleGenAiAudioSpeechOptions.DEFAULT_MODEL)
			.build();

		private RetryTemplate retryTemplate = RetryUtils.DEFAULT_RETRY_TEMPLATE;

		private ObservationRegistry observationRegistry = ObservationRegistry.NOOP;

		private Builder() {
		}

		public Builder connectionDetails(GoogleGenAiTextToSpeechConnectionDetails connectionDetails) {
			this.connectionDetails = connectionDetails;
			return this;
		}

		public Builder options(GoogleGenAiAudioSpeechOptions options) {
			this.options = options;
			return this;
		}

		public Builder retryTemplate(RetryTemplate retryTemplate) {
			this.retryTemplate = retryTemplate;
			return this;
		}

		public Builder observationRegistry(ObservationRegistry observationRegistry) {
			this.observationRegistry = observationRegistry;
			return this;
		}

		public GoogleGenAiTextToSpeechModel build() {
			Assert.notNull(this.connectionDetails, "connectionDetails must not be null");
			return new GoogleGenAiTextToSpeechModel(this.connectionDetails, this.options, this.retryTemplate,
					this.observationRegistry);
		}

	}

}
