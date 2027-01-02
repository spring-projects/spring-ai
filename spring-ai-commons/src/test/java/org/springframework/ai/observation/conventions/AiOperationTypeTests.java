/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.observation.conventions;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link AiOperationType}.
 *
 * @author Thomas Vitale
 */
class AiOperationTypeTests {

	@Test
	void enumValuesShouldBeSortedAlphabetically() {
		List<String> actualNames = Arrays.stream(AiOperationType.values()).map(Enum::name).collect(Collectors.toList());

		List<String> sortedNames = actualNames.stream().sorted().collect(Collectors.toList());

		assertThat(actualNames).as("Enum values should be sorted alphabetically").isEqualTo(sortedNames);
	}

	@Test
	void invokeWorkflowShouldUseTheValueAllowedBySemanticConventions() {
		assertThat(AiOperationType.INVOKE_WORKFLOW.value()).isEqualTo("invoke_workflow");
	}

}
