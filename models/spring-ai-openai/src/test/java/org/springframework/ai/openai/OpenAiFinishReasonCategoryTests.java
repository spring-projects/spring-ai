/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.openai;

import java.util.List;
import java.util.Optional;

import com.openai.core.JsonValue;
import com.openai.models.chat.completions.ChatCompletion;
import com.openai.models.chat.completions.ChatCompletionMessage;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import org.springframework.ai.chat.metadata.FinishReasonCategory;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for the finish reason category that {@link OpenAiChatModel} gives a choice.
 *
 * @author Christian Tzolov
 */
class OpenAiFinishReasonCategoryTests {

	@Test
	void classifiesTheFinishReasonsOfTheApi() {
		assertThat(category(ChatCompletion.Choice.FinishReason.STOP, null)).isEqualTo(FinishReasonCategory.COMPLETED);
		assertThat(category(ChatCompletion.Choice.FinishReason.LENGTH, null)).isEqualTo(FinishReasonCategory.TRUNCATED);
		assertThat(category(ChatCompletion.Choice.FinishReason.TOOL_CALLS, null))
			.isEqualTo(FinishReasonCategory.TOOL_CALL);
		assertThat(category(ChatCompletion.Choice.FinishReason.FUNCTION_CALL, null))
			.isEqualTo(FinishReasonCategory.TOOL_CALL);
		assertThat(category(ChatCompletion.Choice.FinishReason.CONTENT_FILTER, null))
			.isEqualTo(FinishReasonCategory.FILTERED);
	}

	@Test
	void aRefusalIsFilteredAlthoughTheFinishReasonIsAnOrdinaryStop() {
		assertThat(category(ChatCompletion.Choice.FinishReason.STOP, "I'm sorry, I can't help with that."))
			.isEqualTo(FinishReasonCategory.FILTERED);
	}

	@Test
	void anEmptyRefusalIsNotARefusal() {
		assertThat(category(ChatCompletion.Choice.FinishReason.STOP, "")).isEqualTo(FinishReasonCategory.COMPLETED);
	}

	@Test
	void aFinishReasonTheApiDoesNotDefineIsKeptAndClassifiedByItsCommonName() {
		// As an OpenAI-compatible provider may send.
		ChatCompletion.Choice other = choice(ChatCompletion.Choice.FinishReason.of("eos"), null);
		assertThat(OpenAiChatModel.finishReason(other)).isEqualTo("eos");
		assertThat(OpenAiChatModel.finishReasonCategory(other)).isEqualTo(FinishReasonCategory.OTHER);

		ChatCompletion.Choice truncated = choice(ChatCompletion.Choice.FinishReason.of("max_tokens"), null);
		assertThat(OpenAiChatModel.finishReason(truncated)).isEqualTo("max_tokens");
		assertThat(OpenAiChatModel.finishReasonCategory(truncated)).isEqualTo(FinishReasonCategory.TRUNCATED);
	}

	@Test
	void aChoiceWithoutAFinishReasonIsUnknown() {
		// As a streamed chunk before the last one.
		ChatCompletion.Choice choice = choice(ChatCompletion.Choice.FinishReason.of(""), null);
		assertThat(OpenAiChatModel.finishReason(choice)).isNull();
		assertThat(OpenAiChatModel.finishReasonCategory(choice)).isEqualTo(FinishReasonCategory.UNSPECIFIED);
	}

	@Test
	void aFinishReasonTheApiDefinesIsReportedByItsName() {
		assertThat(OpenAiChatModel.finishReason(choice(ChatCompletion.Choice.FinishReason.STOP, null)))
			.isEqualTo("STOP");
	}

	private static FinishReasonCategory category(ChatCompletion.Choice.FinishReason finishReason,
			@Nullable String refusal) {
		return OpenAiChatModel.finishReasonCategory(choice(finishReason, refusal));
	}

	private static ChatCompletion.Choice choice(ChatCompletion.Choice.FinishReason finishReason,
			@Nullable String refusal) {
		return ChatCompletion.Choice.builder()
			.finishReason(finishReason)
			.index(0)
			.logprobs(Optional.empty())
			.message(ChatCompletionMessage.builder()
				.content("")
				.refusal(Optional.ofNullable(refusal))
				.role(JsonValue.from("assistant"))
				.annotations(List.of())
				.toolCalls(List.of())
				.build())
			.build();
	}

}
