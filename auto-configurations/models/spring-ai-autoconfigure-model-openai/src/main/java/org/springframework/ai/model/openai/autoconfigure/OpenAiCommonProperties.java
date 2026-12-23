/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.openai.autoconfigure;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @author Sebastien Deleuze
 */
@ConfigurationProperties(OpenAiCommonProperties.CONFIG_PREFIX)
public class OpenAiCommonProperties extends AbstractOpenAiProperties {

	public static final String CONFIG_PREFIX = "spring.ai.openai";

}
