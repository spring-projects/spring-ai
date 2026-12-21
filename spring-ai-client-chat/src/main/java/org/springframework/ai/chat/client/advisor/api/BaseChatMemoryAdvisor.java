/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.client.advisor.api;

import java.util.Map;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.util.Assert;

/**
 * Base interface for chat memory advisors.
 *
 * @author Mark Pollack
 * @author Thomas Vitale
 * @since 1.0
 */
public interface BaseChatMemoryAdvisor extends BaseAdvisor, MemoryAdvisor {

	/**
	 * Retrieve the conversation ID from the given context.
	 */
	default String getConversationId(Map<String, @Nullable Object> context) {
		Assert.notNull(context, "context cannot be null");
		Assert.noNullElements(context.keySet().toArray(), "context cannot contain null keys");
		Assert.notNull(context.get(ChatMemory.CONVERSATION_ID), "conversationId cannot be null");
		return context.get(ChatMemory.CONVERSATION_ID).toString();
	}

}
