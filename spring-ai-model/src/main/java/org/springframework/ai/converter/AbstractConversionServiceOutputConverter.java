/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.converter;

import org.springframework.core.convert.support.DefaultConversionService;

/**
 * Abstract {@link StructuredOutputConverter} implementation that uses a pre-configured
 * {@link DefaultConversionService} to convert the LLM output into the desired type
 * format.
 *
 * @param <T> Specifies the desired response type.
 * @author Mark Pollack
 * @author Christian Tzolov
 */
public abstract class AbstractConversionServiceOutputConverter<T> implements StructuredOutputConverter<T> {

	private final DefaultConversionService conversionService;

	/**
	 * Create a new {@link AbstractConversionServiceOutputConverter} instance.
	 * @param conversionService the {@link DefaultConversionService} to use for converting
	 * the output.
	 */
	public AbstractConversionServiceOutputConverter(DefaultConversionService conversionService) {
		this.conversionService = conversionService;
	}

	/**
	 * Return the ConversionService used by this converter.
	 * @return the ConversionService used by this converter.
	 */
	public DefaultConversionService getConversionService() {
		return this.conversionService;
	}

}
