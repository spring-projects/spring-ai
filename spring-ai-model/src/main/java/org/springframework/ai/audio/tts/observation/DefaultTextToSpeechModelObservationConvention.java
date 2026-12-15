/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.audio.tts.observation;

import io.micrometer.common.KeyValue;
import io.micrometer.common.KeyValues;

import org.springframework.ai.audio.tts.TextToSpeechOptions;
import org.springframework.util.StringUtils;

/**
 * Default conventions to populate observations for text-to-speech model operations.
 *
 * @author Olivier Le Quellec
 * @author Christian Tzolov
 * @since 2.0.2
 */
public class DefaultTextToSpeechModelObservationConvention implements TextToSpeechModelObservationConvention {

	public static final String DEFAULT_NAME = "gen_ai.client.operation";

	private static final KeyValue REQUEST_MODEL_NONE = KeyValue
		.of(TextToSpeechModelObservationDocumentation.LowCardinalityKeyNames.REQUEST_MODEL, KeyValue.NONE_VALUE);

	@Override
	public String getName() {
		return DEFAULT_NAME;
	}

	@Override
	public String getContextualName(TextToSpeechModelObservationContext context) {
		TextToSpeechOptions options = context.getRequest().getOptions();
		if (options != null && StringUtils.hasText(options.getModel())) {
			return "%s %s".formatted(context.getOperationMetadata().operationType(), options.getModel());
		}
		return context.getOperationMetadata().operationType();
	}

	@Override
	public KeyValues getLowCardinalityKeyValues(TextToSpeechModelObservationContext context) {
		return KeyValues.of(aiOperationType(context), aiProvider(context), requestModel(context));
	}

	protected KeyValue aiOperationType(TextToSpeechModelObservationContext context) {
		return KeyValue.of(TextToSpeechModelObservationDocumentation.LowCardinalityKeyNames.AI_OPERATION_TYPE,
				context.getOperationMetadata().operationType());
	}

	protected KeyValue aiProvider(TextToSpeechModelObservationContext context) {
		return KeyValue.of(TextToSpeechModelObservationDocumentation.LowCardinalityKeyNames.AI_PROVIDER,
				context.getOperationMetadata().provider());
	}

	protected KeyValue requestModel(TextToSpeechModelObservationContext context) {
		TextToSpeechOptions options = context.getRequest().getOptions();
		if (options != null && StringUtils.hasText(options.getModel())) {
			return KeyValue.of(TextToSpeechModelObservationDocumentation.LowCardinalityKeyNames.REQUEST_MODEL,
					options.getModel());
		}
		return REQUEST_MODEL_NONE;
	}

	@Override
	public KeyValues getHighCardinalityKeyValues(TextToSpeechModelObservationContext context) {
		var keyValues = KeyValues.empty();
		keyValues = requestAudioVoice(keyValues, context);
		keyValues = requestAudioResponseFormat(keyValues, context);
		keyValues = requestAudioSpeed(keyValues, context);
		keyValues = requestStream(keyValues, context);
		return keyValues;
	}

	protected KeyValues requestStream(KeyValues keyValues, TextToSpeechModelObservationContext context) {
		if (context.isStreaming()) {
			return keyValues.and(
					TextToSpeechModelObservationDocumentation.HighCardinalityKeyNames.REQUEST_STREAM.asString(),
					String.valueOf(true));
		}
		return keyValues;
	}

	protected KeyValues requestAudioVoice(KeyValues keyValues, TextToSpeechModelObservationContext context) {
		TextToSpeechOptions options = context.getRequest().getOptions();
		if (options != null && StringUtils.hasText(options.getVoice())) {
			return keyValues.and(
					TextToSpeechModelObservationDocumentation.HighCardinalityKeyNames.REQUEST_AUDIO_VOICE.asString(),
					options.getVoice());
		}
		return keyValues;
	}

	protected KeyValues requestAudioResponseFormat(KeyValues keyValues, TextToSpeechModelObservationContext context) {
		TextToSpeechOptions options = context.getRequest().getOptions();
		if (options != null && StringUtils.hasText(options.getFormat())) {
			return keyValues
				.and(TextToSpeechModelObservationDocumentation.HighCardinalityKeyNames.REQUEST_AUDIO_RESPONSE_FORMAT
					.asString(), options.getFormat());
		}
		return keyValues;
	}

	protected KeyValues requestAudioSpeed(KeyValues keyValues, TextToSpeechModelObservationContext context) {
		TextToSpeechOptions options = context.getRequest().getOptions();
		if (options != null && options.getSpeed() != null) {
			return keyValues.and(
					TextToSpeechModelObservationDocumentation.HighCardinalityKeyNames.REQUEST_AUDIO_SPEED.asString(),
					String.valueOf(options.getSpeed()));
		}
		return keyValues;
	}

}
