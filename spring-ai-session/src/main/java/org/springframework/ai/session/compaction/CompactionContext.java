/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.session.compaction;

import org.springframework.util.Assert;

/**
 * The session and active view when a compaction starts.
 *
 * @param sessionId the session being compacted
 * @param currentTurnCount the number of turns in the view evaluated by the trigger
 * @param asynchronous whether the advisor scheduled the compaction asynchronously
 * @since 2.1.2
 * @see CompactionListener
 */
public record CompactionContext(String sessionId, int currentTurnCount, boolean asynchronous) {

	public CompactionContext {
		Assert.hasText(sessionId, "sessionId must not be empty");
		Assert.isTrue(currentTurnCount >= 0, "currentTurnCount must not be negative");
	}

}
