/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.systemone.api.exception;

import java.util.Collection;
import java.util.List;

/**
 * Raised when a response is asked for an answer whose question name it does not carry.
 *
 * @author Christian Tzolov
 * @since 2.1.0
 */
public class SystemOneMissingAnswerException extends SystemOneException {

	private final String name;

	private final List<String> availableNames;

	public SystemOneMissingAnswerException(String name, Collection<String> availableNames) {
		super("No answer named '%s' in the response. Available answers: %s".formatted(name, availableNames));
		this.name = name;
		this.availableNames = List.copyOf(availableNames);
	}

	/**
	 * @return the requested question name
	 */
	public String name() {
		return this.name;
	}

	/**
	 * @return the names the response does carry
	 */
	public List<String> availableNames() {
		return this.availableNames;
	}

}
