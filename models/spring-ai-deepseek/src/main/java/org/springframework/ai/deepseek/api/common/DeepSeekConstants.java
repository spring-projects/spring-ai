/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.deepseek.api.common;

import org.springframework.ai.observation.conventions.AiProvider;

/**
 * @author Geng Rong
 */
public final class DeepSeekConstants {

	public static final String DEFAULT_BASE_URL = "https://api.deepseek.com";

	public static final String DEFAULT_COMPLETIONS_PATH = "/chat/completions";

	public static final String DEFAULT_BETA_PATH = "/beta";

	public static final String PROVIDER_NAME = AiProvider.DEEPSEEK.value();

	private DeepSeekConstants() {

	}

}
