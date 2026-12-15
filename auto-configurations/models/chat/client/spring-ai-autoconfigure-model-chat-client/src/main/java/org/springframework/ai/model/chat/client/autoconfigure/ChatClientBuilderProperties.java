/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.chat.client.autoconfigure;

import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for the chat client builder.
 *
 * @author Christian Tzolov
 * @author Mark Pollack
 * @author Josh Long
 * @author Arjen Poutsma
 * @author Thomas Vitale
 * @author Jonatan Ivanov
 * @since 1.0.0
 */
@ConfigurationProperties(ChatClientBuilderProperties.CONFIG_PREFIX)
public class ChatClientBuilderProperties {

	public static final String CONFIG_PREFIX = "spring.ai.chat.client";

	/**
	 * Enable chat client builder.
	 */
	private boolean enabled = true;

	private final Observations observations = new Observations();

	private final ToolCalling toolCalling = new ToolCalling();

	public Observations getObservations() {
		return this.observations;
	}

	public ToolCalling getToolCalling() {
		return this.toolCalling;
	}

	public boolean isEnabled() {
		return this.enabled;
	}

	public void setEnabled(boolean enabled) {
		this.enabled = enabled;
	}

	public static class ToolCalling {

		/**
		 * Whether to auto-register a {@link ToolCallingAdvisor} in the advisor chain when
		 * tools are present on a call. Set to {@code false} to disable automatic tool
		 * execution and handle tool calls manually (user-controlled tool execution).
		 */
		private boolean enabled = true;

		/**
		 * Order of the auto-registered {@link ToolCallingAdvisor} in the advisor chain.
		 * Controls which advisors are inside the recursive tool-call loop: only advisors
		 * with a higher order value (i.e. downstream in the request direction)
		 * participate in each tool-call iteration.
		 */
		private int advisorOrder = ToolCallingAdvisor.DEFAULT_ORDER;

		public boolean isEnabled() {
			return this.enabled;
		}

		public void setEnabled(boolean enabled) {
			this.enabled = enabled;
		}

		public int getAdvisorOrder() {
			return this.advisorOrder;
		}

		public void setAdvisorOrder(int advisorOrder) {
			this.advisorOrder = advisorOrder;
		}

	}

	public static class Observations {

		/**
		 * Whether to log the prompt content in the observations.
		 */
		private boolean logPrompt = false;

		/**
		 * Whether to log the completion content in the observations.
		 * @since 1.1.0
		 */
		private boolean logCompletion = false;

		public boolean isLogPrompt() {
			return this.logPrompt;
		}

		/**
		 * @return Whether logging completion data is enabled or not.
		 * @since 1.1.0
		 */
		public boolean isLogCompletion() {
			return this.logCompletion;
		}

		public void setLogPrompt(boolean logPrompt) {
			this.logPrompt = logPrompt;
		}

		/**
		 * @param logCompletion should completion data logging be enabled or not.
		 * @since 1.1.0
		 */
		public void setLogCompletion(boolean logCompletion) {
			this.logCompletion = logCompletion;
		}

	}

}
