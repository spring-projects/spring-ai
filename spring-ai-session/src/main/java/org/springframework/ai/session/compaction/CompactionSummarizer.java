/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.session.compaction;

import java.util.List;

import org.springframework.ai.chat.messages.Message;

/**
 * Writes the summary that stands in for the events a {@link WindowCompactionStrategy}
 * covers. The strategy decides the cut; the summarizer only condenses what leaves the
 * view into the messages of a synthetic summary turn, typically a user "shadow prompt"
 * and an assistant summary, so the model keeps seeing a user/assistant alternation.
 *
 * <p>
 * A summarizer that returns no messages declines: the view stays as it is and nothing is
 * written, so a failed model call never loses history.
 *
 * @author Christian Tzolov
 * @since 2.1.0
 */
@FunctionalInterface
public interface CompactionSummarizer {

	/**
	 * Summarizes the events that leave the view.
	 * @param request what to summarize, with the prior summary to build on and the kept
	 * events for continuity
	 * @return the messages of the summary turn, in order; empty to leave the view
	 * unchanged
	 */
	List<Message> summarize(SummaryRequest request);

}
