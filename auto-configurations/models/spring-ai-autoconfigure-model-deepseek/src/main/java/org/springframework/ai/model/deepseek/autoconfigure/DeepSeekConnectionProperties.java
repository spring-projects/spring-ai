/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.deepseek.autoconfigure;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Parent properties for DeepSeek.
 *
 * @author Geng Rong
 */
@ConfigurationProperties(DeepSeekConnectionProperties.CONFIG_PREFIX)
public class DeepSeekConnectionProperties extends DeepSeekParentProperties {

	public static final String CONFIG_PREFIX = "spring.ai.deepseek";

	public static final String DEFAULT_BASE_URL = "https://api.deepseek.com";

	public DeepSeekConnectionProperties() {
		super.setBaseUrl(DEFAULT_BASE_URL);
	}

}
