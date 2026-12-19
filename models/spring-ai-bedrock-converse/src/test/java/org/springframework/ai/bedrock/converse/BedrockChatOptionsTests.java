/*
 * Copyright 2023-present the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.springframework.ai.bedrock.converse;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.bedrockruntime.model.GuardrailStreamProcessingMode;
import software.amazon.awssdk.services.bedrockruntime.model.GuardrailTrace;
import software.amazon.awssdk.services.bedrockruntime.model.ToolChoice;

import org.springframework.ai.bedrock.converse.BedrockChatOptions.Builder;
import org.springframework.ai.model.tool.StructuredOutputChatOptions;
import org.springframework.ai.test.options.AbstractChatOptionsTests;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@link BedrockChatOptions}.
 *
 * @author Sun Yuhan
 * @author Sebastien Deleuze
 */
class BedrockChatOptionsTests extends AbstractChatOptionsTests<BedrockChatOptions, Builder> {

	@Override
	protected Class<BedrockChatOptions> getConcreteOptionsClass() {
		return BedrockChatOptions.class;
	}

	@Override
	protected Builder readyToBuildBuilder() {
		return BedrockChatOptions.builder();
	}

	@Test
	void testBuilderWithAllFields() {
		BedrockChatOptions options = BedrockChatOptions.builder()
			.model("test-model")
			.frequencyPenalty(0.0)
			.maxTokens(100)
			.presencePenalty(0.0)
			.requestParameters(Map.of("requestId", "1234"))
			.stopSequences(List.of("stop1", "stop2"))
			.temperature(0.7)
			.topP(0.8)
			.topK(50)
			.outputSchema("{\"type\":\"object\"}")
			.build();

		assertThat(options)
			.extracting("model", "frequencyPenalty", "maxTokens", "presencePenalty", "requestParameters",
					"stopSequences", "temperature", "topP", "topK")
			.containsExactly("test-model", 0.0, 100, 0.0, Map.of("requestId", "1234"), List.of("stop1", "stop2"), 0.7,
					0.8, 50);
		assertThat(options.getOutputSchema()).isEqualTo("{\"type\":\"object\"}");
	}

	@Test
	void testDefaultValues() {
		BedrockChatOptions options = BedrockChatOptions.builder().build();
		assertThat(options.getModel()).isNull();
		assertThat(options.getFrequencyPenalty()).isNull();
		assertThat(options.getMaxTokens()).isNull();
		assertThat(options.getPresencePenalty()).isNull();
		assertThat(options.getTemperature()).isNull();
		assertThat(options.getTopK()).isNull();
		assertThat(options.getTopP()).isNull();
		assertThat(options.getStopSequences()).isNull();
		assertThat(options.getOutputSchema()).isNull();
		assertThat(options.getGuardrailId()).isNull();
		assertThat(options.getGuardrailVersion()).isNull();
		assertThat(options.getGuardrailTrace()).isNull();
		assertThat(options.getGuardrailStreamProcessingMode()).isNull();
	}

	@Test
	void testImplementsStructuredOutputChatOptions() {
		BedrockChatOptions options = BedrockChatOptions.builder().build();

		assertThat(options).isInstanceOf(StructuredOutputChatOptions.class);
	}

	@Test
	void testCombineWithCollections() {
		BedrockChatOptions base = BedrockChatOptions.builder()
			.requestParameters(Map.of("base-key", "base-value"))
			.build();

		BedrockChatOptions override = BedrockChatOptions.builder()
			.requestParameters(Map.of("override-key", "override-value"))
			.build();

		BedrockChatOptions merged = base.mutate().combineWith(override.mutate()).build();

		assertThat(merged.getRequestParameters()).containsEntry("base-key", "base-value");
		assertThat(merged.getRequestParameters()).containsEntry("override-key", "override-value");
	}

	@Test
	void cloneCreatesIndependentRequestParameters() {
		Map<String, Object> requestParameters = new HashMap<>();
		requestParameters.put("key", "value");

		Builder source = BedrockChatOptions.builder().requestParameters(requestParameters);
		Builder clone = source.clone();
		requestParameters.put("anotherKey", "anotherValue");

		assertThat(clone.build().getRequestParameters()).containsOnlyKeys("key");
	}

	@Test
	void cloneHandlesNullRequestParameters() {
		assertThat(BedrockChatOptions.builder().clone().build().getRequestParameters()).isNull();
	}

	@Test
	void requestParametersSupportsFlatStringValues() {
		Map<String, Object> flatRequestParameters = Map.of("anthropic_version", "bedrock-2023-05-31");

		BedrockChatOptions options = BedrockChatOptions.builder().requestParameters(flatRequestParameters).build();

		assertThat(options.getRequestParameters()).containsEntry("anthropic_version", "bedrock-2023-05-31");
	}

	@Test
	void requestParametersSupportsNestedMapValues() {
		Map<String, Object> nestedRequestParameters = Map.of("output_config", Map.of("effort", "low"));

		BedrockChatOptions options = BedrockChatOptions.builder().requestParameters(nestedRequestParameters).build();

		assertThat(options.getRequestParameters().get("output_config")).isEqualTo(Map.of("effort", "low"));
	}

	@Test
	void requestParametersSupportsMixedFlatAndNestedValuesInOneCall() {
		Map<String, Object> mixedRequestParameters = Map.of("anthropic_version", "bedrock-2023-05-31", "output_config",
				Map.of("effort", "low"));

		BedrockChatOptions options = BedrockChatOptions.builder().requestParameters(mixedRequestParameters).build();

		assertThat(options.getRequestParameters()).containsEntry("anthropic_version", "bedrock-2023-05-31");
		assertThat(options.getRequestParameters().get("output_config")).isEqualTo(Map.of("effort", "low"));
	}

	@Test
	void testBuilderWithGuardrailFields() {
		BedrockChatOptions options = BedrockChatOptions.builder()
			.guardrailId("test-guardrail-123")
			.guardrailVersion("1")
			.build();

		assertThat(options.getGuardrailId()).isEqualTo("test-guardrail-123");
		assertThat(options.getGuardrailVersion()).isEqualTo("1");
	}

	@Test
	void testMutateBuildPreservesGuardrailFields() {
		BedrockChatOptions original = BedrockChatOptions.builder()
			.model("test-model")
			.guardrailId("test-guardrail-123")
			.guardrailVersion("DRAFT")
			.build();

		BedrockChatOptions copied = original.mutate().build();

		assertThat(copied.getGuardrailId()).isEqualTo("test-guardrail-123");
		assertThat(copied.getGuardrailVersion()).isEqualTo("DRAFT");
		assertThat(copied).isNotSameAs(original).isEqualTo(original);
	}

	@Test
	void testMutatePreservesGuardrailFields() {
		BedrockChatOptions original = BedrockChatOptions.builder()
			.guardrailId("test-guardrail-123")
			.guardrailVersion("1")
			.build();

		BedrockChatOptions mutated = original.mutate().model("new-model").build();

		assertThat(mutated.getGuardrailId()).isEqualTo("test-guardrail-123");
		assertThat(mutated.getGuardrailVersion()).isEqualTo("1");
		assertThat(mutated.getModel()).isEqualTo("new-model");
	}

	@Test
	void combineWithOverridesGuardrailFields() {
		BedrockChatOptions base = BedrockChatOptions.builder()
			.guardrailId("base-guardrail")
			.guardrailVersion("1")
			.guardrailTrace(GuardrailTrace.DISABLED)
			.build();
		BedrockChatOptions override = BedrockChatOptions.builder()
			.guardrailId("override-guardrail")
			.guardrailTrace(GuardrailTrace.ENABLED_FULL)
			.guardrailStreamProcessingMode(GuardrailStreamProcessingMode.ASYNC)
			.build();

		BedrockChatOptions merged = base.mutate().combineWith(override.mutate()).build();

		assertThat(merged.getGuardrailId()).isEqualTo("override-guardrail");
		assertThat(merged.getGuardrailVersion()).isEqualTo("1");
		assertThat(merged.getGuardrailTrace()).isEqualTo(GuardrailTrace.ENABLED_FULL);
		assertThat(merged.getGuardrailStreamProcessingMode()).isEqualTo(GuardrailStreamProcessingMode.ASYNC);
		assertThat(merged.mutate().build()).isEqualTo(merged);
	}

	@Test
	void testToolChoiceBuilder() {
		ToolChoice toolChoice = ToolChoice.builder().auto(builder -> builder.build()).build();
		BedrockChatOptions options = BedrockChatOptions.builder().toolChoice(toolChoice).build();

		assertThat(options.getToolChoice()).isEqualTo(toolChoice);
	}

	@Test
	void testToolChoiceDefaultIsNull() {
		BedrockChatOptions options = BedrockChatOptions.builder().build();
		assertThat(options.getToolChoice()).isNull();
	}

	@Test
	void combineWithOverridesToolChoice() {
		ToolChoice auto = ToolChoice.builder().auto(builder -> builder.build()).build();
		ToolChoice any = ToolChoice.builder().any(builder -> builder.build()).build();
		BedrockChatOptions base = BedrockChatOptions.builder().toolChoice(auto).build();
		BedrockChatOptions override = BedrockChatOptions.builder().toolChoice(any).build();
		BedrockChatOptions empty = BedrockChatOptions.builder().build();

		assertThat(base.mutate().combineWith(override.mutate()).build().getToolChoice()).isEqualTo(any);
		assertThat(base.mutate().combineWith(empty.mutate()).build().getToolChoice()).isEqualTo(auto);
	}

	@Test
	void testToolChoiceCopied() {
		ToolChoice toolChoice = ToolChoice.builder().auto(builder -> builder.build()).build();
		BedrockChatOptions original = BedrockChatOptions.builder().model("test-model").toolChoice(toolChoice).build();

		BedrockChatOptions copied = original.mutate().build();

		assertThat(copied).isNotSameAs(original).isEqualTo(original);
		assertThat(copied.getToolChoice()).isEqualTo(toolChoice);
	}

	@Test
	void testToolChoiceIncludedInEquality() {
		ToolChoice toolChoice = ToolChoice.builder().auto(builder -> builder.build()).build();
		BedrockChatOptions with = BedrockChatOptions.builder().model("m").toolChoice(toolChoice).build();
		BedrockChatOptions without = BedrockChatOptions.builder().model("m").build();

		assertThat(with).isNotEqualTo(without);
	}

	@Test
	void testToolChoiceIncludedInHashCode() {
		ToolChoice toolChoice = ToolChoice.builder().auto(builder -> builder.build()).build();
		BedrockChatOptions with = BedrockChatOptions.builder().toolChoice(toolChoice).build();
		BedrockChatOptions without = BedrockChatOptions.builder().build();

		assertThat(with.hashCode()).isNotEqualTo(without.hashCode());
	}

}
