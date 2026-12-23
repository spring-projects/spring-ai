/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.session.compaction;

/**
 * Decides what leaves a session's active view. A strategy is policy, not storage: given
 * the view it says which events leave it (covered), which stay at its front (pinned),
 * which recent events are kept verbatim (preserved), and what summary stands in for the
 * covered ones; it never writes.
 * {@link org.springframework.ai.session.SessionService#compact} records the decision by
 * appending a {@link CompactionBoundary} event and the summary events.
 *
 * @author Christian Tzolov
 * @since 2.1.0
 */
@FunctionalInterface
public interface CompactionStrategy {

	/**
	 * Decides how to compact the view.
	 * @param request the session, its active view and the view's turn count
	 * @return the decision; {@link CompactionResult#unchanged()} when nothing should
	 * leave the view
	 */
	CompactionResult compact(CompactionRequest request);

}
