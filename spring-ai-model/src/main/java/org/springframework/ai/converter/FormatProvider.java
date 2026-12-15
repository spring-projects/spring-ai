/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.converter;

/**
 * Implementations of this interface provide instructions for how the output of a language
 * generative should be formatted.
 *
 * @author Mark Pollack
 */
public interface FormatProvider {

	/**
	 * Get the format of the output of a language generative.
	 * @return Returns a string containing instructions for how the output of a language
	 * generative should be formatted.
	 */
	String getFormat();

}
