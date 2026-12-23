/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.systemone.api.exception;

import org.jspecify.annotations.Nullable;

/**
 * Raised when a request fails without producing an HTTP response, for example on DNS or
 * socket failure.
 *
 * @author Christian Tzolov
 * @since 2.1.0
 */
public class SystemOneApiConnectionException extends SystemOneException {

	public SystemOneApiConnectionException(String message, @Nullable Throwable cause) {
		super(message, cause);
	}

}
