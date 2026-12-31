/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.core.publisher.FluxSink;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;

import static org.assertj.core.api.Assertions.assertThat;

class ChatClientMessageAggregatorTests {

	@Test
	void resubscriptionStartsWithAnEmptyContext() {
		ChatResponse chunk = new ChatResponse(List.of(new Generation(new AssistantMessage("hello"))));
		ChatClientResponse first = new ChatClientResponse(chunk, Map.of("tag", "first"));
		ChatClientResponse second = new ChatClientResponse(chunk, Map.of());
		var responses = List.of(first, second).iterator();
		List<ChatClientResponse> completed = new ArrayList<>();

		List<ChatClientResponse> streamed = new ChatClientMessageAggregator()
			.aggregateChatClientResponse(Flux.defer(() -> Flux.just(responses.next())), completed::add)
			.repeat(1)
			.collectList()
			.block();

		assertThat(streamed.get(0).context()).containsEntry("tag", "first");
		assertThat(streamed.get(1).context()).isEmpty();
		assertThat(completed.get(0).context()).containsEntry("tag", "first");
		assertThat(completed.get(1).context()).isEmpty();
	}

	@Test
	void overlappingSubscriptionsKeepTheirOwnContext() {
		List<FluxSink<ChatClientResponse>> sources = new ArrayList<>();
		List<ChatClientResponse> completed = new ArrayList<>();
		Flux<ChatClientResponse> responses = new ChatClientMessageAggregator()
			.aggregateChatClientResponse(Flux.create(sources::add), completed::add);

		responses.subscribe();
		responses.subscribe();
		sources.get(0).next(response("A1", "a"));
		sources.get(1).next(response("B1", "b"));
		sources.get(0).next(response("A2", "a")).complete();
		sources.get(1).next(response("B2", "b")).complete();

		assertThat(completed).extracting(response -> response.chatResponse().getResult().getOutput().getText())
			.containsExactly("A1A2", "B1B2");
		assertThat(completed.get(0).context()).containsOnlyKeys("a").containsEntry("a", "a");
		assertThat(completed.get(1).context()).containsOnlyKeys("b").containsEntry("b", "b");
	}

	private static ChatClientResponse response(String text, String contextKey) {
		ChatResponse chunk = new ChatResponse(List.of(new Generation(new AssistantMessage(text))));
		return new ChatClientResponse(chunk, Map.of(contextKey, contextKey));
	}

}
