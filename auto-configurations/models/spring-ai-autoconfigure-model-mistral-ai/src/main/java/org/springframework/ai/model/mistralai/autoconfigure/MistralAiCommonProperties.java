/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.mistralai.autoconfigure;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Common properties for Mistral AI.
 *
 * @author Ricken Bazolo
 * @author Christian Tzolov
 * @since 0.8.1
 */
@ConfigurationProperties(MistralAiCommonProperties.CONFIG_PREFIX)
public class MistralAiCommonProperties extends MistralAiParentProperties {

	public static final String CONFIG_PREFIX = "spring.ai.mistralai";

	public static final String DEFAULT_BASE_URL = "https://api.mistral.ai";

	public MistralAiCommonProperties() {
		super.setBaseUrl(DEFAULT_BASE_URL);
	}

}
