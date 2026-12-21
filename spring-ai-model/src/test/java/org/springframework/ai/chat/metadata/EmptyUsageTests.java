/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.metadata;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link EmptyUsage}.
 *
 * @author Christian Tzolov
 */
class EmptyUsageTests {

	@Test
	void reportsZeroTokens() {
		var usage = new EmptyUsage();

		assertThat(usage.getPromptTokens()).isZero();
		assertThat(usage.getCompletionTokens()).isZero();
		assertThat(usage.getTotalTokens()).isZero();
	}

	@Test
	void allInstancesAreEqual() {
		var usage = new EmptyUsage();

		assertThat(usage).isEqualTo(new EmptyUsage()).hasSameHashCodeAs(new EmptyUsage());
		assertThat(usage).isNotEqualTo(new DefaultUsage(0, 0));
		assertThat(usage).isNotEqualTo(new EmptyUsage() {
		});
		assertThat(usage).isNotEqualTo(null);
	}

}
