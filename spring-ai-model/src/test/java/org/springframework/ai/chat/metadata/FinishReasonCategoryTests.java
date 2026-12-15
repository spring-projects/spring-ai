/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.metadata;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@link FinishReasonCategory}.
 *
 * @author Quark
 */
public class FinishReasonCategoryTests {

	@ParameterizedTest
	@CsvSource({
			// OpenAI
			"STOP, COMPLETED", "stop, COMPLETED",
			// Anthropic
			"end_turn, COMPLETED", "END_TURN, COMPLETED",
			// Stop sequence
			"stop_sequence, COMPLETED", "STOP_SEQUENCE, COMPLETED" })
	void shouldCategorizeCompletedReasons(String rawReason, FinishReasonCategory expected) {
		assertThat(FinishReasonCategory.categorize(rawReason)).isEqualTo(expected);
	}

	@ParameterizedTest
	@CsvSource({
			// OpenAI
			"LENGTH, TRUNCATED", "length, TRUNCATED",
			// Anthropic/Gemini/Bedrock
			"max_tokens, TRUNCATED", "MAX_TOKENS, TRUNCATED",
			// Context window
			"context_window_exceeded, TRUNCATED",
			// Anthropic context window
			"model_context_window_exceeded, TRUNCATED" })
	void shouldCategorizeTruncatedReasons(String rawReason, FinishReasonCategory expected) {
		assertThat(FinishReasonCategory.categorize(rawReason)).isEqualTo(expected);
	}

	@ParameterizedTest
	@CsvSource({
			// OpenAI
			"tool_calls, TOOL_CALL", "TOOL_CALLS, TOOL_CALL",
			// Mistral compatibility
			"tool_call, TOOL_CALL", "TOOL_CALL, TOOL_CALL",
			// Anthropic/Bedrock
			"tool_use, TOOL_CALL", "TOOL_USE, TOOL_CALL" })
	void shouldCategorizeToolCallReasons(String rawReason, FinishReasonCategory expected) {
		assertThat(FinishReasonCategory.categorize(rawReason)).isEqualTo(expected);
	}

	@ParameterizedTest
	@CsvSource({
			// OpenAI/Azure
			"content_filter, FILTERED", "CONTENT_FILTER, FILTERED",
			// Gemini
			"safety, FILTERED", "SAFETY, FILTERED", "recitation, FILTERED", "RECITATION, FILTERED",
			// Other safety-related
			"prohibited_content, FILTERED", "spii, FILTERED", "blocklist, FILTERED", "refusal, FILTERED",
			// The refusal of a guardrail advisor
			"guardrailRefusal, FILTERED" })
	void shouldCategorizeFilteredReasons(String rawReason, FinishReasonCategory expected) {
		assertThat(FinishReasonCategory.categorize(rawReason)).isEqualTo(expected);
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = { "   ", "\t", "\n" })
	void shouldCategorizeNullOrBlankAsUnknown(String rawReason) {
		assertThat(FinishReasonCategory.categorize(rawReason)).isEqualTo(FinishReasonCategory.UNSPECIFIED);
	}

	@ParameterizedTest
	@ValueSource(strings = { "unknown_reason", "custom_stop", "model_specific", "foo_bar" })
	void shouldCategorizeUnrecognizedAsOther(String rawReason) {
		assertThat(FinishReasonCategory.categorize(rawReason)).isEqualTo(FinishReasonCategory.OTHER);
	}

	@Test
	void absentReasonIsDistinctFromUnrecognizedReason() {
		assertThat(FinishReasonCategory.categorize(null)).isEqualTo(FinishReasonCategory.UNSPECIFIED);
		assertThat(FinishReasonCategory.categorize("")).isEqualTo(FinishReasonCategory.UNSPECIFIED);
		assertThat(FinishReasonCategory.categorize("   ")).isEqualTo(FinishReasonCategory.UNSPECIFIED);
		assertThat(FinishReasonCategory.categorize("not_a_known_reason")).isEqualTo(FinishReasonCategory.OTHER);
	}

	@Test
	void shouldHandleMixedCaseAndWhitespace() {
		assertThat(FinishReasonCategory.categorize("  STOP  ")).isEqualTo(FinishReasonCategory.COMPLETED);
		assertThat(FinishReasonCategory.categorize("  End_Turn  ")).isEqualTo(FinishReasonCategory.COMPLETED);
		assertThat(FinishReasonCategory.categorize("MAX_TOKENS")).isEqualTo(FinishReasonCategory.TRUNCATED);
	}

	@Test
	void shouldReturnNonNullForAllEnumValues() {
		for (FinishReasonCategory category : FinishReasonCategory.values()) {
			assertThat(category).isNotNull();
		}
	}

}
