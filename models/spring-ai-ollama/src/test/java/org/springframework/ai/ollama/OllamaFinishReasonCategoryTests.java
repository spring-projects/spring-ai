/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.ollama;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;

import org.springframework.ai.chat.metadata.FinishReasonCategory;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for the finish reason category that {@link OllamaChatModel} gives a response.
 *
 * @author Christian Tzolov
 */
class OllamaFinishReasonCategoryTests {

	@ParameterizedTest
	@CsvSource({ "stop, COMPLETED", "length, TRUNCATED", "load, OTHER", "unload, OTHER" })
	void classifiesTheDoneReasonsOfTheApi(String doneReason, FinishReasonCategory expected) {
		assertThat(OllamaChatModel.finishReasonCategory(doneReason, false)).isEqualTo(expected);
	}

	@Test
	void aStopWithToolCallsIsAToolCall() {
		assertThat(OllamaChatModel.finishReasonCategory("stop", true)).isEqualTo(FinishReasonCategory.TOOL_CALL);
		assertThat(OllamaChatModel.finishReasonCategory("length", true)).isEqualTo(FinishReasonCategory.TRUNCATED);
	}

	@ParameterizedTest
	@NullAndEmptySource
	void aResponseWithoutADoneReasonIsUnknown(String doneReason) {
		assertThat(OllamaChatModel.finishReasonCategory(doneReason, false)).isEqualTo(FinishReasonCategory.UNSPECIFIED);
	}

}
