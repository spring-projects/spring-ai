/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.chat.observation.autoconfigure;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for chat model observations.
 *
 * @author Thomas Vitale
 * @author Christian Tzolov
 * @since 1.0.0
 */
@ConfigurationProperties(ChatObservationProperties.CONFIG_PREFIX)
public class ChatObservationProperties {

	public static final String CONFIG_PREFIX = "spring.ai.chat.observations";

	/**
	 * Whether to log the completion content in the observations.
	 */
	private boolean logCompletion = false;

	/**
	 * Whether to log the prompt content in the observations.
	 */
	private boolean logPrompt = false;

	/**
	 * Whether to include error logging in the observations.
	 */
	private boolean includeErrorLogging = false;

	/**
	 * Whether to include the definitions of the tools provided to the model in the
	 * observations.
	 */
	private boolean includeToolDefinitions = false;

	/**
	 * Whether to include the tool descriptions in the tool definitions. Only applies when
	 * the tool definitions are included.
	 */
	private boolean includeToolDefinitionDescriptions = false;

	/**
	 * Whether to include the tool parameter schemas in the tool definitions. Only applies
	 * when the tool definitions are included.
	 */
	private boolean includeToolDefinitionParameters = false;

	public boolean isLogCompletion() {
		return this.logCompletion;
	}

	public void setLogCompletion(boolean logCompletion) {
		this.logCompletion = logCompletion;
	}

	public boolean isLogPrompt() {
		return this.logPrompt;
	}

	public void setLogPrompt(boolean logPrompt) {
		this.logPrompt = logPrompt;
	}

	public boolean isIncludeErrorLogging() {
		return this.includeErrorLogging;
	}

	public void setIncludeErrorLogging(boolean includeErrorLogging) {
		this.includeErrorLogging = includeErrorLogging;
	}

	public boolean isIncludeToolDefinitions() {
		return this.includeToolDefinitions;
	}

	public void setIncludeToolDefinitions(boolean includeToolDefinitions) {
		this.includeToolDefinitions = includeToolDefinitions;
	}

	public boolean isIncludeToolDefinitionDescriptions() {
		return this.includeToolDefinitionDescriptions;
	}

	public void setIncludeToolDefinitionDescriptions(boolean includeToolDefinitionDescriptions) {
		this.includeToolDefinitionDescriptions = includeToolDefinitionDescriptions;
	}

	public boolean isIncludeToolDefinitionParameters() {
		return this.includeToolDefinitionParameters;
	}

	public void setIncludeToolDefinitionParameters(boolean includeToolDefinitionParameters) {
		this.includeToolDefinitionParameters = includeToolDefinitionParameters;
	}

}
