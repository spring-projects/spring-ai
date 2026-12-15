/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.converter;

import org.springframework.core.convert.converter.Converter;

/**
 * Converts the (raw) LLM output into a structured responses of type. The
 * {@link FormatProvider#getFormat()} method should provide the LLM prompt description of
 * the desired format.
 *
 * @param <T> Specifies the desired response type.
 * @author Mark Pollack
 * @author Christian Tzolov
 * @author Filip Hrisafov
 */
public interface StructuredOutputConverter<T> extends Converter<String, T>, FormatProvider {

	/**
	 * Constant for when there is no JSON schema available.
	 */
	String NO_JSON_SCHEMA = "";

	/**
	 * Returns the JSON schema for the structured output of an LLM call.
	 * @return the JSON schema or {@link StructuredOutputConverter#NO_JSON_SCHEMA} if not
	 * available
	 * @since 2.0.0
	 */
	default String getJsonSchema() {
		return NO_JSON_SCHEMA;
	}

}
