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
 * What a {@link CompactionSummarizer} is asked to summarize.
 *
 * @param session the session being compacted
 * @param priorSummary the synthetic events of the summary a previous pass left, oldest
 * first, which the new summary replaces and should build on; empty before the first
 * summary
 * @param covered the conversation events that leave the view, in log order: never a
 * stored system message, which compaction pins or supersedes but does not summarize
 * @param preserved the conversation events that stay in the view after the cut, in log
 * order, for continuity: a summarizer may quote the first few, never summarize them
 * @author Christian Tzolov
 * @since 2.1.0
 */
public record SummaryRequest(Session session, List<SessionEvent> priorSummary, List<SessionEvent> covered,
		List<SessionEvent> preserved) {

	public SummaryRequest {
		Assert.notNull(session, "session must not be null");
		Assert.notNull(priorSummary, "priorSummary must not be null");
		Assert.notEmpty(covered, "covered must not be empty");
		Assert.notNull(preserved, "preserved must not be null");
		priorSummary = List.copyOf(priorSummary);
		covered = List.copyOf(covered);
		preserved = List.copyOf(preserved);
	}

}
