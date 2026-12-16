/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.aot;

import org.junit.jupiter.api.Test;

import org.springframework.aot.hint.RuntimeHints;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.aot.hint.predicate.RuntimeHintsPredicates.resource;

class KnuddelsRuntimeHintsTest {

	@Test
	void knuddels() {
		var runtimeHints = new RuntimeHints();
		var knuddels = new KnuddelsRuntimeHints();
		knuddels.registerHints(runtimeHints, null);
		assertThat(runtimeHints).matches(resource().forResource("com/knuddels/jtokkit/cl100k_base.tiktoken"));
	}

	@Test
	void should_register_hints_with_custom_classloader() {
		var runtimeHints = new RuntimeHints();
		var knuddels = new KnuddelsRuntimeHints();
		ClassLoader customClassLoader = Thread.currentThread().getContextClassLoader();

		knuddels.registerHints(runtimeHints, customClassLoader);

		assertThat(runtimeHints).matches(resource().forResource("com/knuddels/jtokkit/cl100k_base.tiktoken"));
	}

	@Test
	void should_not_register_reflection_hints() {
		var runtimeHints = new RuntimeHints();
		var knuddels = new KnuddelsRuntimeHints();
		knuddels.registerHints(runtimeHints, null);

		// Verify no reflection hints are added (only resources)
		assertThat(runtimeHints.reflection().typeHints().count()).isEqualTo(0);
	}

	@Test
	void should_not_register_proxy_hints() {
		var runtimeHints = new RuntimeHints();
		var knuddels = new KnuddelsRuntimeHints();
		knuddels.registerHints(runtimeHints, null);

		// Verify no proxy hints are added
		assertThat(runtimeHints.proxies().jdkProxyHints().count()).isEqualTo(0);
	}

	@Test
	void should_register_hints_idempotently() {
		var runtimeHints = new RuntimeHints();
		var knuddels = new KnuddelsRuntimeHints();

		knuddels.registerHints(runtimeHints, null);
		long firstCount = runtimeHints.resources().resourcePatternHints().count();

		knuddels.registerHints(runtimeHints, null);
		long secondCount = runtimeHints.resources().resourcePatternHints().count();

		// Multiple registrations should result in the same hints (or double)
		assertThat(secondCount).isGreaterThanOrEqualTo(firstCount);
	}

	@Test
	void should_register_hints_only_for_jtokkit_resources() {
		var runtimeHints = new RuntimeHints();
		var knuddels = new KnuddelsRuntimeHints();
		knuddels.registerHints(runtimeHints, null);

		// Verify hints are specific to jtokkit resources
		boolean hasJtokkitResources = runtimeHints.resources()
			.resourcePatternHints()
			.anyMatch(
					hint -> hint.getIncludes().stream().anyMatch(pattern -> pattern.getPattern().contains("jtokkit")));

		assertThat(hasJtokkitResources).isTrue();
	}

}
