/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.client;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;

import org.springframework.ai.chat.model.ChatResponse;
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

		return Flux.defer(() -> {
			Map<String, @Nullable Object> context = new HashMap<>();
			Flux<ChatResponse> responses = chatClientResponses.mapNotNull(response -> {
				context.putAll(response.context());
				return response.chatResponse();
			});
			return new MessageAggregator()
				.aggregate(responses,
						response -> aggregationHandler
							.accept(ChatClientResponse.builder().chatResponse(response).context(context).build()))
				.map(response -> ChatClientResponse.builder().chatResponse(response).context(context).build());
		});
	}

}
