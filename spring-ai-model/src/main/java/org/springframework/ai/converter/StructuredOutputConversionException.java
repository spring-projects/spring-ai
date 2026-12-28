/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.converter;

import org.springframework.util.Assert;

/**
 * Thrown when model output cannot be converted to the requested structured type. Provides
 * the complete input text before response cleaning, with the conversion failure as the
 * {@linkplain #getCause() cause}.
 *
 * @author Xiangnan Zhang
 * @since 2.1.2
 * @see BeanOutputConverter
 */
public class StructuredOutputConversionException extends RuntimeException {

	private final String text;

	/**
	 * Create an exception retaining the original model output.
	 * @param message a description of the conversion failure
	 * @param text the complete input text before response cleaning
	 * @param cause the underlying conversion failure
	 * @since 2.1.2
	 */
	public StructuredOutputConversionException(String message, String text, Throwable cause) {
		super(message, cause);
		Assert.notNull(text, "text cannot be null");
		this.text = text;
	}

	/**
	 * Return the complete input text, including any whitespace, thinking tags or Markdown
	 * code fences removed during response cleaning.
	 * @return the original, untruncated input text
	 * @since 2.1.2
	 */
	public String getText() {
		return this.text;
	}

}
