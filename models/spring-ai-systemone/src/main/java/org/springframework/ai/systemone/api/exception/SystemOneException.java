/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.systemone.api.exception;

import org.jspecify.annotations.Nullable;

/**
 * Base class for every failure raised by the System One client.
 *
 * @author Christian Tzolov
 * @since 2.1.0
 */
public class SystemOneException extends RuntimeException {

	public SystemOneException(String message) {
		super(message);
	}

	public SystemOneException(String message, @Nullable Throwable cause) {
		super(message, cause);
	}

}
