/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.tool;

/**
 * Determines what {@link DefaultToolCallingManager} does when a configured tool call
 * limit (per tool name or total per turn) is exceeded.
 *
 * @author Christian Tzolov
 * @since 2.0.1
 */
public enum ToolCallLimitBehavior {

	/**
	 * Throw a {@link ToolCallLimitExceededException} carrying the tool calls executed so
	 * far, aborting the current batch of tool calls immediately.
	 */
	THROW,

	/**
	 * Skip invoking the tool callback and instead return a
	 * {@link org.springframework.ai.chat.messages.ToolResponseMessage.ToolResponse}
	 * explaining that the limit was reached, letting the model see the rejection and
	 * decide how to proceed.
	 */
	RETURN_ERROR_RESPONSE

}
