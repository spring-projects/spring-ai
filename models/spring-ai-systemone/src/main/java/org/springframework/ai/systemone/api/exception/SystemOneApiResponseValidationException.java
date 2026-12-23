/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.systemone.api.exception;

import org.jspecify.annotations.Nullable;

import org.springframework.http.HttpHeaders;

/**
 * Raised when a successful HTTP response is missing data the client requires, for example
 * an empty body or an absent {@code answers} map.
 *
 * @author Christian Tzolov
 * @since 2.1.0
 */
public class SystemOneApiResponseValidationException extends SystemOneApiException {

	private final @Nullable String fieldPath;

	public SystemOneApiResponseValidationException(String message, int status, @Nullable String body,
			HttpHeaders headers, String endpoint, @Nullable String fieldPath) {
		super(message, status, body, headers, endpoint);
		this.fieldPath = fieldPath;
	}

	/**
	 * @return the dotted path to the offending field, or {@code null} when the whole body
	 * was missing
	 */
	public @Nullable String fieldPath() {
		return this.fieldPath;
	}

}
