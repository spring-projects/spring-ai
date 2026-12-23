/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.systemone.api.exception;

import java.time.Duration;

import org.jspecify.annotations.Nullable;

import org.springframework.http.HttpHeaders;

/**
 * Raised on HTTP 429. The account has exceeded its rate limit; back off and retry. The
 * server may state how long to wait, in which case {@link #retryAfter()} carries it and a
 * policy wrapped by {@code SystemOneRetryUtils.honouringRetryAfter} waits that long.
 *
 * @author Christian Tzolov
 * @since 2.1.0
 */
public class SystemOneRateLimitException extends SystemOneApiException {

	/** Non-standard header used by the API to state the wait in milliseconds. */
	public static final String RETRY_AFTER_MS_HEADER = "retry-after-ms";

	private final @Nullable Long retryAfterMs;

	public SystemOneRateLimitException(String message, int status, @Nullable String body, HttpHeaders headers,
			String endpoint, @Nullable Long retryAfterMs) {
		super(message, status, body, headers, endpoint);
		this.retryAfterMs = retryAfterMs;
	}

	/**
	 * @return the server's requested wait in milliseconds, or {@code null} when it did
	 * not state one
	 */
	public @Nullable Long retryAfterMs() {
		return this.retryAfterMs;
	}

	/**
	 * @return the server's requested wait, or {@code null} when it did not state one
	 */
	public @Nullable Duration retryAfter() {
		return this.retryAfterMs == null ? null : Duration.ofMillis(this.retryAfterMs);
	}

}
