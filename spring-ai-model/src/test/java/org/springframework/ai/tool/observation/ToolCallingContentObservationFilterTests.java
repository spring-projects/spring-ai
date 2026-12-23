/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.tool.observation;

import io.micrometer.common.KeyValue;
import io.micrometer.observation.Observation;
import org.junit.jupiter.api.Test;

import org.springframework.ai.tool.definition.ToolDefinition;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ToolCallingContentObservationFilter}.
 *
 * @author Thomas Vitale
 */
class ToolCallingContentObservationFilterTests {

	ToolCallingContentObservationFilter observationFilter = new ToolCallingContentObservationFilter();

	@Test
	void whenNotSupportedObservationContextThenReturnOriginalContext() {
		var expectedContext = new Observation.Context();
		var actualContext = this.observationFilter.map(expectedContext);

		assertThat(actualContext).isEqualTo(expectedContext);
	}

	@Test
	void augmentContext() {
		var originalContext = ToolCallingObservationContext.builder()
			.toolDefinition(ToolDefinition.builder().name("toolA").description("description").inputSchema("{}").build())
			.toolCallArguments("input")
			.toolCallResult("result")
			.build();
		var augmentedContext = this.observationFilter.map(originalContext);

		assertThat(augmentedContext.getHighCardinalityKeyValues()).contains(KeyValue
			.of(ToolCallingObservationDocumentation.HighCardinalityKeyNames.TOOL_CALL_ARGUMENTS.asString(), "input"));
		assertThat(augmentedContext.getHighCardinalityKeyValues()).contains(KeyValue
			.of(ToolCallingObservationDocumentation.HighCardinalityKeyNames.TOOL_CALL_RESULT.asString(), "result"));
	}

	@Test
	void augmentContextWhenNullResult() {
		var originalContext = ToolCallingObservationContext.builder()
			.toolDefinition(ToolDefinition.builder().name("toolA").description("description").inputSchema("{}").build())
			.toolCallArguments("input")
			.toolCallResult("result")
			.build();
		var augmentedContext = this.observationFilter.map(originalContext);

		assertThat(augmentedContext.getHighCardinalityKeyValues()).contains(KeyValue
			.of(ToolCallingObservationDocumentation.HighCardinalityKeyNames.TOOL_CALL_ARGUMENTS.asString(), "input"));
		assertThat(augmentedContext.getHighCardinalityKeyValues()
			.stream()
			.filter(kv -> kv.getKey()
				.equals(ToolCallingObservationDocumentation.HighCardinalityKeyNames.TOOL_CALL_RESULT.name())))
			.isEmpty();
	}

	@Test
	void whenToolCallArgumentsIsEmptyStringThenHighCardinalityKeyValueIsEmptyJsonString() {
		var originalContext = ToolCallingObservationContext.builder()
			.toolDefinition(ToolDefinition.builder().name("toolA").description("description").inputSchema("{}").build())
			.toolCallArguments("")
			.toolCallResult("result")
			.build();
		var augmentedContext = this.observationFilter.map(originalContext);

		assertThat(augmentedContext.getHighCardinalityKeyValues()).contains(KeyValue
			.of(ToolCallingObservationDocumentation.HighCardinalityKeyNames.TOOL_CALL_ARGUMENTS.asString(), "{}"));
		assertThat(augmentedContext.getHighCardinalityKeyValues()).contains(KeyValue
			.of(ToolCallingObservationDocumentation.HighCardinalityKeyNames.TOOL_CALL_RESULT.asString(), "result"));
	}

	@Test
	void whenToolCallResultIsEmptyStringThenHighCardinalityKeyValueIsEmpty() {
		var originalContext = ToolCallingObservationContext.builder()
			.toolDefinition(ToolDefinition.builder().name("toolA").description("description").inputSchema("{}").build())
			.toolCallArguments("input")
			.toolCallResult("")
			.build();
		var augmentedContext = this.observationFilter.map(originalContext);

		assertThat(augmentedContext.getHighCardinalityKeyValues()).contains(KeyValue
			.of(ToolCallingObservationDocumentation.HighCardinalityKeyNames.TOOL_CALL_ARGUMENTS.asString(), "input"));
		assertThat(augmentedContext.getHighCardinalityKeyValues()).contains(KeyValue
			.of(ToolCallingObservationDocumentation.HighCardinalityKeyNames.TOOL_CALL_RESULT.asString(), ""));
	}

	@Test
	void whenFilterAppliedMultipleTimesThenIdempotent() {
		var originalContext = ToolCallingObservationContext.builder()
			.toolDefinition(ToolDefinition.builder().name("toolA").description("description").inputSchema("{}").build())
			.toolCallArguments("input")
			.toolCallResult("result")
			.build();

		var augmentedOnce = this.observationFilter.map(originalContext);
		var augmentedTwice = this.observationFilter.map(augmentedOnce);

		// Count occurrences of each key
		long argumentsCount = augmentedTwice.getHighCardinalityKeyValues()
			.stream()
			.filter(kv -> kv.getKey()
				.equals(ToolCallingObservationDocumentation.HighCardinalityKeyNames.TOOL_CALL_ARGUMENTS.asString()))
			.count();
		long resultCount = augmentedTwice.getHighCardinalityKeyValues()
			.stream()
			.filter(kv -> kv.getKey()
				.equals(ToolCallingObservationDocumentation.HighCardinalityKeyNames.TOOL_CALL_RESULT.asString()))
			.count();

		// Should not duplicate keys
		assertThat(argumentsCount).isEqualTo(1);
		assertThat(resultCount).isEqualTo(1);
	}

}
