/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.openai.responses;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import org.springframework.ai.chat.metadata.FinishReasonCategory;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for the finish reason category that {@link ResponsesItemMapper} gives a response.
 *
 * @author Christian Tzolov
 */
class ResponsesFinishReasonCategoryTests {

	@ParameterizedTest
	@CsvSource({ "STOP, COMPLETED", "LENGTH, TRUNCATED", "TOOL_CALLS, TOOL_CALL", "CONTENT_FILTER, FILTERED",
			"INCOMPLETE, OTHER", "CANCELLED, OTHER" })
	void classifiesTheDerivedFinishReasons(String finishReason, FinishReasonCategory expected) {
		assertThat(ResponsesItemMapper.finishReasonCategory(finishReason, "")).isEqualTo(expected);
	}

	@ParameterizedTest
	@CsvSource({ "STOP", "TOOL_CALLS" })
	void aRefusalIsFilteredWhateverTheFinishReason(String finishReason) {
		assertThat(ResponsesItemMapper.finishReasonCategory(finishReason, "I can't help with that."))
			.isEqualTo(FinishReasonCategory.FILTERED);
	}

}
