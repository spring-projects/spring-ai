/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.minimization;

/**
 * How {@link DataMinimizationPolicy} rewrites a matched span.
 *
 * @author Lordwill Kandiro
 * @since 2.1.2
 */
public enum ReplacementStyle {

	/**
	 * Replace each match with a category placeholder, for example
	 * {@code [REDACTED:email]}.
	 */
	MASK,

	/**
	 * Delete each matched span from the text.
	 */
	REMOVE

}
