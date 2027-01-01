/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.deepseek;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;

import org.springframework.ai.chat.metadata.FinishReasonCategory;
import org.springframework.ai.deepseek.api.DeepSeekApi.ChatCompletionFinishReason;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for the finish reason category that {@link DeepSeekChatModel} gives a choice.
 *
 * @author Christian Tzolov
 */
class DeepSeekFinishReasonCategoryTests {

	@ParameterizedTest
	@CsvSource({ "STOP, COMPLETED", "LENGTH, TRUNCATED", "TOOL_CALLS, TOOL_CALL", "TOOL_CALL, TOOL_CALL",
			"CONTENT_FILTER, FILTERED", "INSUFFICIENT_SYSTEM_RESOURCE, OTHER", "ABORTED, OTHER" })
	void classifiesTheFinishReasonsOfTheApi(ChatCompletionFinishReason finishReason, FinishReasonCategory expected) {
		assertThat(DeepSeekChatModel.finishReasonCategory(finishReason)).isEqualTo(expected);
	}

	@ParameterizedTest
	@NullSource
	void aChoiceWithoutAFinishReasonIsUnknown(ChatCompletionFinishReason finishReason) {
		assertThat(DeepSeekChatModel.finishReasonCategory(finishReason)).isEqualTo(FinishReasonCategory.UNSPECIFIED);
	}

}
