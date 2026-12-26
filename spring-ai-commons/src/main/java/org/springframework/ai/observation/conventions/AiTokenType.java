/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.observation.conventions;

/**
 * Types of tokens produced and consumed in an AI operation. Based on the OpenTelemetry
 * Semantic Conventions for AI Systems.
 *
 * @author Thomas Vitale
 * @since 1.0.0
 * @see <a href=
 * "https://github.com/open-telemetry/semantic-conventions/tree/main/docs/gen-ai">OTel
 * Semantic Conventions</a>.
 */
public enum AiTokenType {

// @formatter:off

	/**
	 * Input token.
	 */
	INPUT("input"),
	/**
	 * Output token.
	 */
	OUTPUT("output"),
	/**
	 * Total token.
	 */
	TOTAL("total");

	private final String value;

	AiTokenType(String value) {
		this.value = value;
	}

	/**
	 * Return the value of the token type.
	 * @return the value of the token type
	 */
	public String value() {
		return this.value;
	}

// @formatter:on

}
