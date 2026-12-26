/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.systemone.api.response;

import com.fasterxml.jackson.annotation.JsonValue;

/**
 * The discriminator values an answer can carry. {@link #UNKNOWN} is not a wire value; it
 * marks an answer kind this client version does not model yet.
 *
 * @author Christian Tzolov
 * @since 2.1.0
 */
public enum AnswerType {

	NOUL("noul"), CHOICE("choice"), SCORE("score"), UNKNOWN("unknown");

	private final String value;

	AnswerType(String value) {
		this.value = value;
	}

	@JsonValue
	public String value() {
		return this.value;
	}

}
