/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.client.advisor;

import java.util.List;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.metadata.ChatGenerationMetadata;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link AdvisorUtils}.
 *
 * @author ghdcksgml1
 * @author Thomas Vitale
 * @author Christian Tzolov
 */
class AdvisorUtilsTests {

	@Nested
	class OnFinishReason {

		@Test
		void whenChatResponseIsNullThenReturnFalse() {
			ChatClientResponse chatClientResponse = mock(ChatClientResponse.class);
			given(chatClientResponse.chatResponse()).willReturn(null);

			boolean result = AdvisorUtils.onFinishReason().test(chatClientResponse);

			assertFalse(result);
		}

		@Test
		void whenChatResponseResultsIsNullThenReturnFalse() {
			ChatClientResponse chatClientResponse = mock(ChatClientResponse.class);
			ChatResponse chatResponse = mock(ChatResponse.class);

			given(chatResponse.getResults()).willReturn(null);
			given(chatClientResponse.chatResponse()).willReturn(chatResponse);

			boolean result = AdvisorUtils.onFinishReason().test(chatClientResponse);

			assertFalse(result);
		}

		@Test
		void whenChatIsRunningThenReturnFalse() {
			ChatClientResponse chatClientResponse = mock(ChatClientResponse.class);
			ChatResponse chatResponse = mock(ChatResponse.class);

			Generation generation = new Generation(new AssistantMessage("running.."), ChatGenerationMetadata.NULL);

			given(chatResponse.getResults()).willReturn(List.of(generation));
			given(chatClientResponse.chatResponse()).willReturn(chatResponse);

			boolean result = AdvisorUtils.onFinishReason().test(chatClientResponse);

			assertFalse(result);
		}

		@Test
		void whenChatIsStopThenReturnTrue() {
			ChatClientResponse chatClientResponse = mock(ChatClientResponse.class);
			ChatResponse chatResponse = mock(ChatResponse.class);

			Generation generation = new Generation(new AssistantMessage("finish."),
					ChatGenerationMetadata.builder().finishReason("STOP").build());

			given(chatResponse.getResults()).willReturn(List.of(generation));
			given(chatClientResponse.chatResponse()).willReturn(chatResponse);

			boolean result = AdvisorUtils.onFinishReason().test(chatClientResponse);

			assertTrue(result);
		}

	}

}
