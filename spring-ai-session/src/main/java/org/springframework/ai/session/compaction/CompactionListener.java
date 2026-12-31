/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.session.compaction;

/**
 * Observes compaction attempts made by a session turn advisor. A trigger that does not
 * fire produces no callbacks. Callbacks run on the thread doing the compaction and can
 * run concurrently for different sessions.
 * <p>
 * A runtime exception from a callback is logged and does not affect compaction.
 *
 * @since 2.1.2
 * @see org.springframework.ai.session.SessionService#compact
 */
public interface CompactionListener {

	/**
	 * Called after the trigger fires, just before the strategy runs.
	 * @param context the compaction about to start
	 * @since 2.1.2
	 */
	default void onCompactionStarted(CompactionContext context) {
	}

	/**
	 * Called when the session service returns, after any retries of the boundary write.
	 * The result is {@linkplain CompactionResult#isUnchanged() unchanged} if the strategy
	 * covered nothing or a concurrent write prevented compaction.
	 * @param context the context at the start of this attempt
	 * @param result the final result returned by the session service
	 * @since 2.1.2
	 */
	default void onCompactionFinished(CompactionContext context, CompactionResult result) {
	}

	/**
	 * Called when the strategy or the subsequent boundary write fails.
	 * @param context the context at the start of this attempt
	 * @param failure the exception that ended the attempt
	 * @since 2.1.2
	 */
	default void onCompactionFailed(CompactionContext context, Throwable failure) {
	}

}
