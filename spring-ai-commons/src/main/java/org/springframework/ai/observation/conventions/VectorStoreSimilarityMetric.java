/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.observation.conventions;

/**
 * Types of similarity metrics used in vector store operations. Based on the OpenTelemetry
 * Semantic Conventions for Vector Databases.
 *
 * @author Christian Tzolov
 * @author Thomas Vitale
 * @since 1.0.0
 * @see <a href=
 * "https://github.com/open-telemetry/semantic-conventions/tree/main/docs/database">DB
 * Semantic Conventions</a>.
 */
public enum VectorStoreSimilarityMetric {

	// @formatter:off

	/**
	 *  The cosine metric.
	 */
	COSINE("cosine"),

	/**
	 * The dot product metric.
	 */
	DOT("dot"),

	/**
	 * The euclidean distance metric.
	 */
	EUCLIDEAN("euclidean"),

	/**
	 * The manhattan distance metric.
	 */
	MANHATTAN("manhattan");

	private final String value;

	VectorStoreSimilarityMetric(String value) {
		this.value = value;
	}

	public String value() {
		return this.value;
	}

	// @formatter:on

}
