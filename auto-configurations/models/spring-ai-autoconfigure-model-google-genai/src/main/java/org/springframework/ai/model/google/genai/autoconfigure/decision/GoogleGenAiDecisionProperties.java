/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.google.genai.autoconfigure.decision;

import org.springframework.ai.google.genai.decision.GoogleGenAiDecisionOptions;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for the Google GenAI decision model.
 *
 * @author Christian Tzolov
 * @since 2.1.1
 */
@ConfigurationProperties(GoogleGenAiDecisionProperties.CONFIG_PREFIX)
public class GoogleGenAiDecisionProperties {

	public static final String CONFIG_PREFIX = "spring.ai.google.genai.decision";

	/**
	 * The Gemini decision model to use.
	 */
	private String model = GoogleGenAiDecisionOptions.DEFAULT_MODEL;

	public String getModel() {
		return this.model;
	}

	public void setModel(String model) {
		this.model = model;
	}

	/**
	 * The options of the decision model.
	 * @return the options
	 */
	public GoogleGenAiDecisionOptions toOptions() {
		return GoogleGenAiDecisionOptions.builder().model(this.model).build();
	}

}
