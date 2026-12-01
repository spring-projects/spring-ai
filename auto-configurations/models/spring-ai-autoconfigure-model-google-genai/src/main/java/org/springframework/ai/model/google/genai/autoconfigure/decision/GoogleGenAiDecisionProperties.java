/*
 * Copyright 2023-present the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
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
