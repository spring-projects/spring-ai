/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.bedrock.converse.api;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import software.amazon.awssdk.services.bedrockruntime.model.StopReason;

import org.springframework.ai.chat.metadata.FinishReasonCategory;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for the finish reason category that the Bedrock Converse model gives a response.
 *
 * @author Christian Tzolov
 */
class ConverseFinishReasonCategoryTests {

	@ParameterizedTest
	@CsvSource({ "end_turn, COMPLETED", "stop_sequence, COMPLETED", "max_tokens, TRUNCATED",
			"model_context_window_exceeded, TRUNCATED", "tool_use, TOOL_CALL", "guardrail_intervened, FILTERED",
			"content_filtered, FILTERED", "malformed_model_output, OTHER", "malformed_tool_use, OTHER",
			"something_new, OTHER" })
	void classifiesTheStopReasonsOfTheApi(String stopReason, FinishReasonCategory expected) {
		assertThat(ConverseApiUtils.finishReasonCategory(StopReason.fromValue(stopReason))).isEqualTo(expected);
	}

	@ParameterizedTest
	@NullSource
	void aResponseWithoutAStopReasonIsUnknown(StopReason stopReason) {
		assertThat(ConverseApiUtils.finishReasonCategory(stopReason)).isEqualTo(FinishReasonCategory.UNSPECIFIED);
	}

}
