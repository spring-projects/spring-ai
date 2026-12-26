/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.session.compaction;

import java.util.List;

import org.springframework.ai.session.Session;
import org.springframework.ai.session.SessionEvent;
import org.springframework.util.Assert;

/**
 * What a {@link CompactionTrigger} and a {@link CompactionStrategy} decide on.
 *
 * @param session the session
 * @param events its active view, oldest first
 * @param currentTurnCount the turns in the view: its non-synthetic user messages
 * @author Christian Tzolov
 * @since 2.1.0
 */
public record CompactionRequest(Session session, List<SessionEvent> events, int currentTurnCount) {

	/** A request for the session and its view, counting the turns. */
	public static CompactionRequest of(Session session, List<SessionEvent> events) {
		Assert.notNull(session, "session must not be null");
		Assert.notNull(events, "events must not be null");
		// Count only non-synthetic USER messages: a synthetic summary turn's shadow
		// prompt
		// is not a real turn.
		int turnCount = (int) events.stream().filter(e -> !e.isSynthetic()).filter(SessionEvent::isTurnStart).count();
		return new CompactionRequest(session, events, turnCount);
	}

}
