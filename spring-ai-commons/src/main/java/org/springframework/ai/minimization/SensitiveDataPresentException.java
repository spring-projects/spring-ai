/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.minimization;

import java.util.List;

/**
 * Thrown by {@link DataMinimizationPolicy#sanitize(String)} when fail-closed mode is
 * enabled and at least one match is found.
 *
 * @author Lordwill Kandiro
 * @since 2.1.2
 */
public class SensitiveDataPresentException extends RuntimeException {

	private final List<SensitiveDataMatch> matches;

	public SensitiveDataPresentException(List<SensitiveDataMatch> matches) {
		super("Sensitive data detected (" + matches.size() + " match(es)); fail-closed policy refused to proceed");
		this.matches = List.copyOf(matches);
	}

	/**
	 * The matches that caused the refusal. Callers that log this exception should avoid
	 * writing {@link SensitiveDataMatch#value()}.
	 * @return the matches, never {@code null}
	 */
	public List<SensitiveDataMatch> getMatches() {
		return this.matches;
	}

}
