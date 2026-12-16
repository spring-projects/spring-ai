/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.metadata;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for the finish reason category that a chat model sets on
 * {@link ChatGenerationMetadata}.
 *
 * @author Christian Tzolov
 */
class ChatGenerationMetadataCategoryTests {

	@Test
	void theCategoryOfTheChatModelWinsOverTheRawFinishReason() {
		// The provider reported an ordinary stop and the refusal in another field. Only
		// the chat model can tell.
		ChatGenerationMetadata metadata = ChatGenerationMetadata.builder()
			.finishReason("STOP")
			.finishReasonCategory(FinishReasonCategory.FILTERED)
			.build();

		assertThat(metadata.getFinishReason()).isEqualTo("STOP");
		assertThat(metadata.getFinishReasonCategory()).isEqualTo(FinishReasonCategory.FILTERED);
	}

	@Test
	void withoutACategoryTheRawFinishReasonIsClassified() {
		ChatGenerationMetadata metadata = ChatGenerationMetadata.builder().finishReason("content_filter").build();

		assertThat(metadata.getFinishReasonCategory()).isEqualTo(FinishReasonCategory.FILTERED);
	}

	@Test
	void aNullCategoryFallsBackToTheRawFinishReason() {
		ChatGenerationMetadata metadata = ChatGenerationMetadata.builder()
			.finishReason("max_tokens")
			.finishReasonCategory(null)
			.build();

		assertThat(metadata.getFinishReasonCategory()).isEqualTo(FinishReasonCategory.TRUNCATED);
	}

	@Test
	void theCategoryIsPartOfEquality() {
		ChatGenerationMetadata derived = ChatGenerationMetadata.builder().finishReason("STOP").build();
		ChatGenerationMetadata classified = ChatGenerationMetadata.builder()
			.finishReason("STOP")
			.finishReasonCategory(FinishReasonCategory.FILTERED)
			.build();
		ChatGenerationMetadata same = ChatGenerationMetadata.builder()
			.finishReason("STOP")
			.finishReasonCategory(FinishReasonCategory.FILTERED)
			.build();

		assertThat(classified).isNotEqualTo(derived);
		assertThat(classified).isEqualTo(same).hasSameHashCodeAs(same);
	}

	@Test
	void aCategoryThatAgreesWithTheRawFinishReasonDoesNotChangeEquality() {
		// What a chat model returns still equals the metadata a test builds by hand.
		ChatGenerationMetadata byHand = ChatGenerationMetadata.builder().finishReason("STOP").build();
		ChatGenerationMetadata byChatModel = ChatGenerationMetadata.builder()
			.finishReason("STOP")
			.finishReasonCategory(FinishReasonCategory.COMPLETED)
			.build();

		assertThat(byChatModel).isEqualTo(byHand).hasSameHashCodeAs(byHand);
	}

}
