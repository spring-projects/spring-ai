/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.observation;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.observation.ModelObservationContext;
import org.springframework.ai.observation.AiOperationMetadata;
import org.springframework.ai.observation.conventions.AiOperationType;
import org.springframework.util.Assert;

/**
 * Context used to store metadata for chat model exchanges.
 *
 * @author Thomas Vitale
 * @since 1.0.0
 */
public class ChatModelObservationContext extends ModelObservationContext<Prompt, ChatResponse> {

	private final boolean streaming;

	private final @Nullable String conversationId;

	ChatModelObservationContext(Prompt prompt, String provider, boolean streaming, @Nullable String conversationId) {
		super(prompt,
				AiOperationMetadata.builder().operationType(AiOperationType.CHAT.value()).provider(provider).build());
		this.streaming = streaming;
		this.conversationId = conversationId;
	}

	public boolean isStreaming() {
		return this.streaming;
	}

	/**
	 * Return the unique identifier for the conversation, if available.
	 * @return the conversation identifier, or {@code null}
	 * @since 2.0.1
	 */
	public @Nullable String getConversationId() {
		return this.conversationId;
	}

	public static Builder builder() {
		return new Builder();
	}

	public static final class Builder {

		private @Nullable Prompt prompt;

		private @Nullable String provider;

		private boolean streaming;

		private @Nullable String conversationId;

		private Builder() {
		}

		public Builder prompt(Prompt prompt) {
			this.prompt = prompt;
			return this;
		}

		public Builder provider(String provider) {
			this.provider = provider;
			return this;
		}

		public Builder streaming(boolean streaming) {
			this.streaming = streaming;
			return this;
		}

		/**
		 * Configure the unique identifier for the conversation.
		 * @param conversationId the conversation identifier
		 * @return this builder
		 * @since 2.0.1
		 */
		public Builder conversationId(@Nullable String conversationId) {
			this.conversationId = conversationId;
			return this;
		}

		public ChatModelObservationContext build() {
			Assert.state(this.prompt != null, "Prompt must not be null");
			Assert.state(this.provider != null, "Provider must not be null");
			return new ChatModelObservationContext(this.prompt, this.provider, this.streaming, this.conversationId);
		}

	}

}
