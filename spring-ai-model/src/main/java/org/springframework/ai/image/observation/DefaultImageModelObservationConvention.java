/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.image.observation;

import io.micrometer.common.KeyValue;
import io.micrometer.common.KeyValues;

import org.springframework.ai.image.ImageOptions;
import org.springframework.util.StringUtils;

/**
 * Default conventions to populate observations for image model operations.
 *
 * @author Thomas Vitale
 * @since 1.0.0
 */
public class DefaultImageModelObservationConvention implements ImageModelObservationConvention {

	public static final String DEFAULT_NAME = "gen_ai.client.operation";

	private static final KeyValue REQUEST_MODEL_NONE = KeyValue
		.of(ImageModelObservationDocumentation.LowCardinalityKeyNames.REQUEST_MODEL, KeyValue.NONE_VALUE);

	@Override
	public String getName() {
		return DEFAULT_NAME;
	}

	@Override
	public String getContextualName(ImageModelObservationContext context) {
		ImageOptions options = context.getRequest().getOptions();
		if (options != null && StringUtils.hasText(options.getModel())) {
			return "%s %s".formatted(context.getOperationMetadata().operationType(), options.getModel());
		}
		return context.getOperationMetadata().operationType();
	}

	@Override
	public KeyValues getLowCardinalityKeyValues(ImageModelObservationContext context) {
		return KeyValues.of(aiOperationType(context), aiProvider(context), requestModel(context));
	}

	protected KeyValue aiOperationType(ImageModelObservationContext context) {
		return KeyValue.of(ImageModelObservationDocumentation.LowCardinalityKeyNames.AI_OPERATION_TYPE,
				context.getOperationMetadata().operationType());
	}

	protected KeyValue aiProvider(ImageModelObservationContext context) {
		return KeyValue.of(ImageModelObservationDocumentation.LowCardinalityKeyNames.AI_PROVIDER,
				context.getOperationMetadata().provider());
	}

	protected KeyValue requestModel(ImageModelObservationContext context) {
		ImageOptions options = context.getRequest().getOptions();
		if (options != null && StringUtils.hasText(options.getModel())) {
			return KeyValue.of(ImageModelObservationDocumentation.LowCardinalityKeyNames.REQUEST_MODEL,
					options.getModel());
		}
		return REQUEST_MODEL_NONE;
	}

	@Override
	public KeyValues getHighCardinalityKeyValues(ImageModelObservationContext context) {
		var keyValues = KeyValues.empty();
		// Request
		keyValues = requestImageFormat(keyValues, context);
		keyValues = requestImageSize(keyValues, context);
		keyValues = requestImageStyle(keyValues, context);
		// Error
		keyValues = errorType(keyValues, context);
		return keyValues;
	}

	/**
	 * Add {@code error.type} when the operation ended with an error. Successful
	 * operations carry no error type, as the OpenTelemetry conventions require.
	 * @since 2.1.0
	 */
	protected KeyValues errorType(KeyValues keyValues, ImageModelObservationContext context) {
		Throwable error = context.getError();
		if (error == null) {
			return keyValues;
		}
		Class<?> errorClass = error.getClass();
		String canonicalName = errorClass.getCanonicalName();
		return keyValues.and(ImageModelObservationDocumentation.HighCardinalityKeyNames.ERROR_TYPE.asString(),
				canonicalName != null ? canonicalName : errorClass.getName());
	}

	// Request

	protected KeyValues requestImageFormat(KeyValues keyValues, ImageModelObservationContext context) {
		ImageOptions options = context.getRequest().getOptions();
		if (options != null && StringUtils.hasText(options.getResponseFormat())) {
			return keyValues.and(
					ImageModelObservationDocumentation.HighCardinalityKeyNames.REQUEST_IMAGE_RESPONSE_FORMAT.asString(),
					options.getResponseFormat());
		}
		return keyValues;
	}

	protected KeyValues requestImageSize(KeyValues keyValues, ImageModelObservationContext context) {
		ImageOptions options = context.getRequest().getOptions();
		if (options != null && options.getWidth() != null && options.getHeight() != null) {
			return keyValues.and(
					ImageModelObservationDocumentation.HighCardinalityKeyNames.REQUEST_IMAGE_SIZE.asString(),
					"%sx%s".formatted(options.getWidth(), options.getHeight()));
		}
		return keyValues;
	}

	protected KeyValues requestImageStyle(KeyValues keyValues, ImageModelObservationContext context) {
		ImageOptions options = context.getRequest().getOptions();
		if (options != null && StringUtils.hasText(options.getStyle())) {
			return keyValues.and(
					ImageModelObservationDocumentation.HighCardinalityKeyNames.REQUEST_IMAGE_STYLE.asString(),
					options.getStyle());
		}
		return keyValues;
	}

}
