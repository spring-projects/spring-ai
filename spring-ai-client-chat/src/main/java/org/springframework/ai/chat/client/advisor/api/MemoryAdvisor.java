/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.client.advisor.api;

/**
 * Marker interface for advisors that own the memory lifecycle. An advisor implementing
 * this interface takes responsibility for managing the chat memory, including storing,
 * retrieving, and updating conversation context.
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

}
