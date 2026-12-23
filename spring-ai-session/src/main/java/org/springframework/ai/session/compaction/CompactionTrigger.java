/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.session.compaction;

/**
 * Decides whether a session's active view is compacted.
 *
 * @author Christian Tzolov
 * @since 2.1.0
 */
@FunctionalInterface
public interface CompactionTrigger {

	/** Whether the view should be compacted now. */
	boolean shouldCompact(CompactionRequest request);

}
