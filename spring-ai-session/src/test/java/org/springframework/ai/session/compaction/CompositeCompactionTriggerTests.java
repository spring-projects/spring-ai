/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.session.compaction;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * Tests for {@link CompositeCompactionTrigger}.
 *
 * @author xiangnzhang
 * @author Christian Tzolov
 */
class CompositeCompactionTriggerTests extends CompactionTestSupport {

	private final CompactionRequest request = request(List.of());

	@Test
	void firesWhenAnyTriggerFires() {
		CompactionTrigger trigger = CompositeCompactionTrigger.anyOf(req -> false, req -> true);

		assertThat(trigger.shouldCompact(this.request)).isTrue();
	}

	@Test
	void doesNotFireWhenNoTriggerFires() {
		CompactionTrigger trigger = CompositeCompactionTrigger.anyOf(req -> false, req -> false);

		assertThat(trigger.shouldCompact(this.request)).isFalse();
	}

	@Test
	void stopsAtFirstMatchingTrigger() {
		AtomicBoolean secondInvoked = new AtomicBoolean();
		CompactionTrigger trigger = CompositeCompactionTrigger.anyOf(req -> true, req -> {
			secondInvoked.set(true);
			return false;
		});

		assertThat(trigger.shouldCompact(this.request)).isTrue();
		assertThat(secondInvoked).isFalse();
	}

	@Test
	void rejectsEmptyTriggers() {
		assertThatIllegalArgumentException().isThrownBy(() -> CompositeCompactionTrigger.anyOf())
			.withMessageContaining("triggers must not be empty");
	}

	@Test
	void rejectsNullTrigger() {
		assertThatIllegalArgumentException().isThrownBy(() -> CompositeCompactionTrigger.anyOf(req -> false, null))
			.withMessageContaining("triggers must not contain null elements");
	}

}
