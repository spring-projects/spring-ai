/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.retry;

import org.jspecify.annotations.Nullable;

/**
 * Root of the hierarchy of Model access exceptions that are considered non-transient -
 * where a retry of the same operation would fail unless the cause of the Exception is
 * corrected.
 *
 * @author Christian Tzolov
 * @since 0.8.1
 */
public class NonTransientAiException extends RuntimeException {

	/**
	 * Constructor with message.
	 * @param message the exception message
	 */
	public NonTransientAiException(final String message) {
		super(message);
	}

	/**
	 * Constructor with message and cause.
	 * @param message the exception message
	 * @param cause the exception cause
	 */
	public NonTransientAiException(final String message, final @Nullable Throwable cause) {
		super(message, cause);
	}

}
