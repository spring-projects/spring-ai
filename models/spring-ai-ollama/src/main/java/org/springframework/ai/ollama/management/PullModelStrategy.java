/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.ollama.management;

/**
 * Strategy for pulling Ollama models.
 *
 * @author Thomas Vitale
 * @since 1.0.0
 */
public enum PullModelStrategy {

	/**
	 * Always pull the model, even if it's already available. Useful to ensure you're
	 * using the latest version of that model.
	 */
	ALWAYS,

	/**
	 * Only pull the model if it's not already available. It might be an older version of
	 * the model.
	 */
	WHEN_MISSING,

	/**
	 * Never pull the model.
	 */
	NEVER

}
