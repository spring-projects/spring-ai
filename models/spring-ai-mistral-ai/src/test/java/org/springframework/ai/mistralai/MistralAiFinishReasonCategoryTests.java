/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mistralai;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;

import org.springframework.ai.chat.metadata.FinishReasonCategory;
import org.springframework.ai.mistralai.api.MistralAiApi;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for the finish reason category that {@link MistralAiChatModel} gives a choice.
 *
 * @author Christian Tzolov
 */
class MistralAiFinishReasonCategoryTests {

	@ParameterizedTest
	@CsvSource({ "STOP, COMPLETED", "LENGTH, TRUNCATED", "MODEL_LENGTH, TRUNCATED", "TOOL_CALLS, TOOL_CALL",
			"ERROR, OTHER" })
	void classifiesTheFinishReasonsOfTheApi(MistralAiApi.FinishReason finishReason, FinishReasonCategory expected) {
		assertThat(MistralAiChatModel.finishReasonCategory(finishReason)).isEqualTo(expected);
	}

	@ParameterizedTest
	@NullSource
	void aChoiceWithoutAFinishReasonIsUnknown(MistralAiApi.FinishReason finishReason) {
		assertThat(MistralAiChatModel.finishReasonCategory(finishReason)).isEqualTo(FinishReasonCategory.UNSPECIFIED);
	}

}
