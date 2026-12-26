/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.observation.conventions;

/**
 * Collection of metric attributes used in AI observations. Based on the OpenTelemetry
 * Semantic Conventions for AI Systems.
 *
 * @author Thomas Vitale
 * @since 1.0.0
 * @see <a href=
 * "https://github.com/open-telemetry/semantic-conventions/tree/main/docs/gen-ai">OTel
 * Semantic Conventions</a>.
 */
public enum AiObservationMetricAttributes {

// @formatter:off

	/**
	 * The type of token being counted (input, output, total).
	 */
	TOKEN_TYPE("gen_ai.token.type");

	private final String value;

	AiObservationMetricAttributes(String value) {
		this.value = value;
	}

	/**
	 * Return the value of the metric attribute.
	 * @return the value of the metric attribute
	 */
	public String value() {
		return this.value;
	}

// @formatter:on

}
