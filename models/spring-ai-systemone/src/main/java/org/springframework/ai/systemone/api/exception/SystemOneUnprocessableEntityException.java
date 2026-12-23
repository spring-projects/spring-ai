/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.systemone.api.exception;

import org.jspecify.annotations.Nullable;

import org.springframework.http.HttpHeaders;

/**
 * Raised on HTTP 422. The request body failed server validation.
 *
 * @author Christian Tzolov
 * @since 2.1.0
 */
public class SystemOneUnprocessableEntityException extends SystemOneApiException {

	public SystemOneUnprocessableEntityException(String message, int status, @Nullable String body, HttpHeaders headers,
			String endpoint) {
		super(message, status, body, headers, endpoint);
	}

}
