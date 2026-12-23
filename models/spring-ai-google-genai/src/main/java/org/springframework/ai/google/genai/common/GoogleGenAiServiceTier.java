/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.google.genai.common;

/**
 * The service tier to use for the request.
 *
 * @author Sébastien Deleuze
 * @since 2.0.0
 */
public enum GoogleGenAiServiceTier {

	/**
	 * The standard service tier.
	 */
	STANDARD("standard"),

	/**
	 * The priority service tier.
	 */
	PRIORITY("priority"),

	/**
	 * The flex service tier.
	 */
	FLEX("flex");

	private final String value;

	GoogleGenAiServiceTier(String value) {
		this.value = value;
	}

	public String getValue() {
		return this.value;
	}

}
