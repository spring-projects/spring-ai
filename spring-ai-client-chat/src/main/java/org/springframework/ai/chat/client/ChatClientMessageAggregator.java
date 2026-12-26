/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.client;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import reactor.core.publisher.Flux;

import org.springframework.ai.chat.model.MessageAggregator;

/**
 * Helper that for streaming chat responses, aggregate the chat response messages into a
 * single AssistantMessage. Job is performed in parallel to the chat response processing.
 *
 * @author Christian Tzolov
 * @author Alexandros Pappas
 * @author Thomas Vitale
 * @since 1.0.0
 */
public class ChatClientMessageAggregator {

	@SuppressWarnings("NullAway") // https://github.com/uber/NullAway/issues/1350
	public Flux<ChatClientResponse> aggregateChatClientResponse(Flux<ChatClientResponse> chatClientResponses,
			Consumer<ChatClientResponse> aggregationHandler) {

		AtomicReference<Map<String, Object>> context = new AtomicReference<>(new HashMap<>());

		return new MessageAggregator().aggregate(chatClientResponses.mapNotNull(chatClientResponse -> {
			context.get().putAll(chatClientResponse.context());
			return chatClientResponse.chatResponse();
		}), aggregatedChatResponse -> {
			ChatClientResponse aggregatedChatClientResponse = ChatClientResponse.builder()
				.chatResponse(aggregatedChatResponse)
				.context(context.get())
				.build();
			aggregationHandler.accept(aggregatedChatClientResponse);
		}).map(chatResponse -> ChatClientResponse.builder().chatResponse(chatResponse).context(context.get()).build());
	}

}
