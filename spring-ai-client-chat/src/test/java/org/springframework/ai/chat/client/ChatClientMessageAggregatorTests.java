/*
 * Copyright 2023-present the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.springframework.ai.chat.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;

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

}
