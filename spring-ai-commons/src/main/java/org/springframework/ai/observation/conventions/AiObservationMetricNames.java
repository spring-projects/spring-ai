/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.observation.conventions;

/**
 * Enumeration of metric names used in AI observations.
 * <p>
 * Based on OpenTelemetry's Semantic Conventions for AI systems.
 *
 * @author Thomas Vitale
 * @since 1.0.0
 * @see <a href=
 * "https://github.com/open-telemetry/semantic-conventions/tree/main/docs/gen-ai">OTel
 * Semantic Conventions</a>.
 */
public enum AiObservationMetricNames {

	/**
	 * The duration of the AI operation.
	 */
	OPERATION_DURATION("gen_ai.client.operation.duration"),
	/**
	 * The time elapsed until the first response chunk was received.
	 */
	TIME_TO_FIRST_CHUNK("gen_ai.client.operation.time_to_first_chunk"),
	/**
	 * The number of AI operations.
	 */
	TOKEN_USAGE("gen_ai.client.token.usage");

	private final String value;

	AiObservationMetricNames(String value) {
		this.value = value;
	}

	/**
	 * Return the value of the metric name.
	 * @return the value of the metric name
	 */
	public String value() {
		return this.value;
	}

}
