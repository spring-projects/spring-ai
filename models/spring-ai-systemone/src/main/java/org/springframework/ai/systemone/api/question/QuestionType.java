/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.systemone.api.question;

import com.fasterxml.jackson.annotation.JsonValue;

/**
 * The discriminator values of the three System One question primitives.
 *
 * @author Christian Tzolov
 * @since 2.1.0
 */
public enum QuestionType {

	/** Binary truth assessment. */
	NOUL("noul"),

	/** Selection of one label out of a set. */
	CHOICE("choice"),

	/** Placement on an ordered rubric. */
	SCORE("score");

	private final String value;

	QuestionType(String value) {
		this.value = value;
	}

	@JsonValue
	public String value() {
		return this.value;
	}

}
