/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.openai.autoconfigure;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.openai.OpenAiDecisionOptions;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for the OpenAI decision model.
 *
 * @author Thomas Vitale
 * @since 2.1.0
 */
@ConfigurationProperties(OpenAiDecisionProperties.CONFIG_PREFIX)
public class OpenAiDecisionProperties extends AbstractOpenAiProperties {

	public static final String CONFIG_PREFIX = "spring.ai.openai.decision";

	/**
	 * Stable identifier of the end user, sent to OpenAI to help detect abuse.
	 */
	private @Nullable String safetyIdentifier;

	public @Nullable String getSafetyIdentifier() {
		return this.safetyIdentifier;
	}

	public void setSafetyIdentifier(@Nullable String safetyIdentifier) {
		this.safetyIdentifier = safetyIdentifier;
	}

	public OpenAiDecisionOptions toOptions() {
		OpenAiDecisionOptions.Builder builder = OpenAiDecisionOptions.builder();
		if (this.getModel() != null) {
			builder.model(this.getModel());
		}
		if (this.safetyIdentifier != null) {
			builder.safetyIdentifier(this.safetyIdentifier);
		}
		return builder.build();
	}

}
