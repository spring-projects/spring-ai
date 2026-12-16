/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.ollama.autoconfigure;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.ollama.decision.OllamaDecisionOptions;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Ollama Decision autoconfiguration properties.
 *
 * @author Thomas Vitale
 * @since 2.1.0
 */
@ConfigurationProperties(OllamaDecisionProperties.CONFIG_PREFIX)
public class OllamaDecisionProperties {

	public static final String CONFIG_PREFIX = "spring.ai.ollama.decision";

	/**
	 * The decision model to use. Defaults to {@code d1-omni:600m}.
	 */
	private @Nullable String model;

	public @Nullable String getModel() {
		return this.model;
	}

	public void setModel(@Nullable String model) {
		this.model = model;
	}

	public OllamaDecisionOptions toOptions() {
		return OllamaDecisionOptions.builder().model(this.model).build();
	}

}
