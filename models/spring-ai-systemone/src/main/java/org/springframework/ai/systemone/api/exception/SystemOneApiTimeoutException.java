/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.systemone.api.exception;

import java.time.Duration;

import org.jspecify.annotations.Nullable;

/**
 * Raised when a request exceeds its configured timeout.
 *
 * @author Christian Tzolov
 * @since 2.1.0
 */
public class SystemOneApiTimeoutException extends SystemOneApiConnectionException {

	private final @Nullable Duration timeout;

	public SystemOneApiTimeoutException(String message, @Nullable Duration timeout, @Nullable Throwable cause) {
		super(message, cause);
		this.timeout = timeout;
	}

	/**
	 * @return the timeout that was exceeded, or {@code null} when it is not known
	 */
	public @Nullable Duration timeout() {
		return this.timeout;
	}

}
