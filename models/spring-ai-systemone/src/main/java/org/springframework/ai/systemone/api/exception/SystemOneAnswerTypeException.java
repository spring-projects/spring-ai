/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.systemone.api.exception;

import org.springframework.ai.systemone.api.response.AnswerType;

/**
 * Raised when an answer is read as the wrong primitive, for example calling
 * {@code score(..)} on a question that was asked as a noul.
 *
 * @author Christian Tzolov
 * @since 2.1.0
 */
public class SystemOneAnswerTypeException extends SystemOneException {

	private final String name;

	private final AnswerType expected;

	private final AnswerType actual;

	public SystemOneAnswerTypeException(String name, AnswerType expected, AnswerType actual) {
		super("Answer '%s' is a %s answer, not a %s answer".formatted(name, actual.value(), expected.value()));
		this.name = name;
		this.expected = expected;
		this.actual = actual;
	}

	public String name() {
		return this.name;
	}

	public AnswerType expected() {
		return this.expected;
	}

	public AnswerType actual() {
		return this.actual;
	}

}
