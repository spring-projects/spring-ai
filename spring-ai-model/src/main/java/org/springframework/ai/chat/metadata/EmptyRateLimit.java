/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.metadata;

import java.time.Duration;

/**
 * A RateLimit implementation that returns zero for all property getters
 *
 * @author John Blum
 * @since 0.7.0
 */
public class EmptyRateLimit implements RateLimit {

	@Override
	public Long getRequestsLimit() {
		return 0L;
	}

	@Override
	public Long getRequestsRemaining() {
		return 0L;
	}

	@Override
	public Duration getRequestsReset() {
		return Duration.ZERO;
	}

	@Override
	public Long getTokensLimit() {
		return 0L;
	}

	@Override
	public Long getTokensRemaining() {
		return 0L;
	}

	@Override
	public Duration getTokensReset() {
		return Duration.ZERO;
	}

}
