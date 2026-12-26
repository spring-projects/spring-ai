/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.anthropic.autoconfigure;

import java.util.Map;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.anthropic.AnthropicCacheOptions;
import org.springframework.ai.anthropic.AnthropicCacheStrategy;
import org.springframework.ai.anthropic.AnthropicCacheTtl;
import org.springframework.ai.chat.messages.MessageType;

public class AnthropicCacheProperties {

	private @Nullable AnthropicCacheStrategy strategy;

	private @Nullable Map<MessageType, AnthropicCacheTtl> messageTypeTtl;

	private @Nullable Map<MessageType, Integer> messageTypeMinContentLengths;

	private @Nullable Boolean multiBlockSystemCaching;

	public @Nullable AnthropicCacheStrategy getStrategy() {
		return this.strategy;
	}

	public void setStrategy(@Nullable AnthropicCacheStrategy strategy) {
		this.strategy = strategy;
	}

	public @Nullable Map<MessageType, AnthropicCacheTtl> getMessageTypeTtl() {
		return this.messageTypeTtl;
	}

	public void setMessageTypeTtl(@Nullable Map<MessageType, AnthropicCacheTtl> messageTypeTtl) {
		this.messageTypeTtl = messageTypeTtl;
	}

	public @Nullable Map<MessageType, Integer> getMessageTypeMinContentLengths() {
		return this.messageTypeMinContentLengths;
	}

	public void setMessageTypeMinContentLengths(@Nullable Map<MessageType, Integer> messageTypeMinContentLengths) {
		this.messageTypeMinContentLengths = messageTypeMinContentLengths;
	}

	public @Nullable Boolean getMultiBlockSystemCaching() {
		return this.multiBlockSystemCaching;
	}

	public void setMultiBlockSystemCaching(@Nullable Boolean multiBlockSystemCaching) {
		this.multiBlockSystemCaching = multiBlockSystemCaching;
	}

	public AnthropicCacheOptions toOptions() {
		return AnthropicCacheOptions.builder()
			.strategy(this.strategy)
			.messageTypeTtl(this.messageTypeTtl)
			.messageTypeMinContentLengths(this.messageTypeMinContentLengths)
			.multiBlockSystemCaching(this.multiBlockSystemCaching)
			.build();
	}

}
