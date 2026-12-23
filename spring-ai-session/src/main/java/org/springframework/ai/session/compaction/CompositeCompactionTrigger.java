/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.session.compaction;

import java.util.Arrays;
import java.util.List;

import org.springframework.util.Assert;

/**
 * Fires when any of its triggers fires. The triggers are evaluated in the order given and
 * the evaluation stops at the first one that fires, so list the cheaper triggers first.
 *
 * @author Christian Tzolov
 * @since 2.1.0
 */
public final class CompositeCompactionTrigger implements CompactionTrigger {

	private final List<CompactionTrigger> triggers;

	private CompositeCompactionTrigger(List<CompactionTrigger> triggers) {
		Assert.notEmpty(triggers, "triggers must not be empty");
		this.triggers = List.copyOf(triggers);
	}

	/**
	 * A trigger that fires when any of the given triggers fires, evaluating them in order
	 * up to the first one that does.
	 * @throws IllegalArgumentException if no trigger is given or one of them is
	 * {@code null}
	 */
	public static CompositeCompactionTrigger anyOf(CompactionTrigger... triggers) {
		Assert.notEmpty(triggers, "triggers must not be empty");
		Assert.noNullElements(triggers, "triggers must not contain null elements");
		return new CompositeCompactionTrigger(Arrays.asList(triggers));
	}

	@Override
	public boolean shouldCompact(CompactionRequest request) {
		return this.triggers.stream().anyMatch(t -> t.shouldCompact(request));
	}

}
