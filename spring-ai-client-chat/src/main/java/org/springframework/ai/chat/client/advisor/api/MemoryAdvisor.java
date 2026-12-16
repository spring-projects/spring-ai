/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.client.advisor.api;

import java.util.Map;

import org.jspecify.annotations.Nullable;

import org.springframework.util.Assert;

/**
 * An advisor that owns the memory lifecycle: it stores, retrieves and updates the
 * conversation a request belongs to, named by {@link #CONVERSATION_ID}.
 *
 * <p>
 * {@link org.springframework.ai.chat.client.DefaultChatClient} uses this marker to detect
 * whether a memory advisor is already present in the chain, and to avoid auto-registering
 * a duplicate when memory management is configured on the {@code ChatClient}.
 *
 * @author Christian Tzolov
 * @since 2.0.0
 * @see org.springframework.ai.chat.client.advisor.api.BaseChatMemoryAdvisor
 */
public interface MemoryAdvisor extends Advisor {

	/**
	 * The advisor context key of the conversation a request belongs to. Memory advisors
	 * read it to find the conversation or session, and the {@code ChatClient} observation
	 * records it. Set with
	 * {@code .advisors(a -> a.param(MemoryAdvisor.CONVERSATION_ID, conversationId))}.
	 */
	String CONVERSATION_ID = "chat_memory_conversation_id";

	/**
	 * Retrieve the conversation ID from the given context.
	 */
	default String getConversationId(Map<String, @Nullable Object> context) {
		Assert.notNull(context, "context cannot be null");
		Assert.noNullElements(context.keySet().toArray(), "context cannot contain null keys");
		Assert.notNull(context.get(CONVERSATION_ID), "conversationId cannot be null");
		return context.get(CONVERSATION_ID).toString();
	}

}
