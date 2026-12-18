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

package org.springframework.ai.chat.client.advisor.api;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;

/**
 * Carries the stored and augmented forms of a user message between a memory advisor and a
 * model advisor.
 *
 * @param original the user message stored by the memory advisor
 * @param augmented the user message after prompt augmentation
 * @since 2.1.1
 */
public record UserMessageReplay(UserMessage original, UserMessage augmented) {

	/** Advisor context key for the current request's replay information. */
	public static final String CONTEXT_KEY = "spring.ai.chat.client.user.message.replay";

	private static final String HISTORICAL_TEXT = CONTEXT_KEY + ".text";

	/**
	 * Marks a historical user message for replay at the model boundary, leaving the
	 * original text available to query transformers and other advisors.
	 * @param user the stored user message
	 * @param text the text previously sent to the model
	 * @return the marked message
	 * @since 2.1.1
	 */
	public static UserMessage withModelText(UserMessage user, String text) {
		var metadata = new HashMap<>(user.getMetadata());
		metadata.put(HISTORICAL_TEXT, new HistoricalText(user.getText(), text));
		return user.mutate().metadata(metadata).build();
	}

	/**
	 * Applies historical text and captures the current user message after all prompt
	 * augmentation.
	 * @param request the request about to reach the chat model
	 * @return the model-bound request
	 * @since 2.1.1
	 */
	public static ChatClientRequest prepare(ChatClientRequest request) {
		Prompt prompt = replayHistory(request.prompt());
		if (request.context().get(CONTEXT_KEY) instanceof UserMessageReplay replay) {
			Map<String, @Nullable Object> context = new HashMap<>(request.context());
			context.put(CONTEXT_KEY, new UserMessageReplay(replay.original(), prompt.getUserMessage()));
			return new ChatClientRequest(prompt, context);
		}
		return prompt == request.prompt() ? request : new ChatClientRequest(prompt, request.context());
	}

	private static Prompt replayHistory(Prompt prompt) {
		List<Message> messages = prompt.getInstructions();
		List<Message> replayed = null;
		for (int i = 0; i < messages.size(); i++) {
			if (messages.get(i) instanceof UserMessage user
					&& user.getMetadata().get(HISTORICAL_TEXT) instanceof HistoricalText text) {
				if (replayed == null) {
					replayed = new ArrayList<>(messages);
				}
				var metadata = new HashMap<>(user.getMetadata());
				metadata.remove(HISTORICAL_TEXT);
				var builder = user.mutate().metadata(metadata);
				// RAG can augment the current user again during a tool continuation.
				if (Objects.equals(user.getText(), text.original())) {
					builder.text(text.augmented());
				}
				replayed.set(i, builder.build());
			}
		}
		return replayed == null ? prompt : prompt.mutate().messages(replayed).build();
	}

	private record HistoricalText(@Nullable String original, String augmented) {
	}

}
