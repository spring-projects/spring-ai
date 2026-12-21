/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.aot;

import org.junit.jupiter.api.Test;

import org.springframework.ai.tool.execution.DefaultToolCallResultConverter;
import org.springframework.aot.hint.RuntimeHints;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.springframework.aot.hint.predicate.RuntimeHintsPredicates.reflection;

/**
 * Unit tests for {@link ToolRuntimeHints}.
 */
class ToolRuntimeHintsTests {

	@Test
	void registerHints() {
		RuntimeHints runtimeHints = new RuntimeHints();
		ToolRuntimeHints toolRuntimeHints = new ToolRuntimeHints();
		toolRuntimeHints.registerHints(runtimeHints, null);
		assertThat(runtimeHints).matches(reflection().onType(DefaultToolCallResultConverter.class));
	}

	@Test
	void registerHintsWithNullClassLoader() {
		RuntimeHints runtimeHints = new RuntimeHints();
		ToolRuntimeHints toolRuntimeHints = new ToolRuntimeHints();

		// Should not throw exception with null ClassLoader
		assertThatCode(() -> toolRuntimeHints.registerHints(runtimeHints, null)).doesNotThrowAnyException();
	}

	@Test
	void registerHintsWithCustomClassLoader() {
		RuntimeHints runtimeHints = new RuntimeHints();
		ToolRuntimeHints toolRuntimeHints = new ToolRuntimeHints();
		ClassLoader customClassLoader = Thread.currentThread().getContextClassLoader();

		toolRuntimeHints.registerHints(runtimeHints, customClassLoader);

		assertThat(runtimeHints).matches(reflection().onType(DefaultToolCallResultConverter.class));
	}

	@Test
	void registerHintsMultipleTimes() {
		RuntimeHints runtimeHints = new RuntimeHints();
		ToolRuntimeHints toolRuntimeHints = new ToolRuntimeHints();

		toolRuntimeHints.registerHints(runtimeHints, null);
		toolRuntimeHints.registerHints(runtimeHints, null);

		assertThat(runtimeHints).matches(reflection().onType(DefaultToolCallResultConverter.class));
	}

	@Test
	void toolRuntimeHintsInstanceCreation() {
		assertThatCode(() -> new ToolRuntimeHints()).doesNotThrowAnyException();

		ToolRuntimeHints hints1 = new ToolRuntimeHints();
		ToolRuntimeHints hints2 = new ToolRuntimeHints();

		assertThat(hints1).isNotSameAs(hints2);
	}

}
