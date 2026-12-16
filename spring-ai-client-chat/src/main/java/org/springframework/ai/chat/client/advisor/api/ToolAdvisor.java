/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.client.advisor.api;

/**
 * Marker interface for advisors that own the tool-call lifecycle. An advisor implementing
 * this interface takes responsibility for executing tools and driving the tool-call loop,
 * replacing the model-internal tool execution path.
 *
 * <p>
 * {@link org.springframework.ai.chat.client.DefaultChatClient} uses this marker to detect
 * whether a tool-call handling advisor is already present in the chain, and to avoid
 * auto-registering a duplicate.
 *
 * @author Christian Tzolov
 * @since 2.0.0
 * @see org.springframework.ai.chat.client.advisor.ToolCallingAdvisor
 */
public interface ToolAdvisor extends Advisor {

}
