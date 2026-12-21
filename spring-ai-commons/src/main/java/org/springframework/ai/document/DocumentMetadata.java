/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.document;

/**
 * Common set of metadata keys used in {@link Document}s by {@link DocumentReader}s and
 * VectorStores.
 *
 * @author Thomas Vitale
 * @since 1.0.0
 */
public enum DocumentMetadata {

// @formatter:off

	/**
	 * Measure of distance between the document embedding and the query vector.
	 * The lower the distance, the more they are similar.
	 * It's the opposite of the similarity score.
	 */
	DISTANCE("distance");

	private final String value;

	DocumentMetadata(String value) {
		this.value = value;
	}

	public String value() {
		return this.value;
	}

// @formatter:on

	@Override
	public String toString() {
		return this.value;
	}

}
