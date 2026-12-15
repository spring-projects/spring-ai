/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.client.advisor.api;

import org.springframework.core.Ordered;

/**
 * Parent advisor interface for all advisors.
 *
 * @author Christian Tzolov
 * @author Dariusz Jedrzejczyk
 * @since 1.0.0
 * @see CallAdvisor
 * @see StreamAdvisor
 * @see BaseAdvisor
 */
public interface Advisor extends Ordered {

	/**
	 * Default order for chat-memory advisors. Placed before (outside)
	 * {@link org.springframework.ai.chat.client.advisor.ToolCallingAdvisor#DEFAULT_ORDER}
	 * so the memory advisor wraps the tool-call loop, and the {@code ToolCallingAdvisor}
	 * manages its own intermediate conversation history.
	 */
	int DEFAULT_CHAT_MEMORY_PRECEDENCE_ORDER = Ordered.HIGHEST_PRECEDENCE + 200;

	/**
	 * Return the name of the advisor.
	 * @return the advisor name.
	 */
	String getName();

}
