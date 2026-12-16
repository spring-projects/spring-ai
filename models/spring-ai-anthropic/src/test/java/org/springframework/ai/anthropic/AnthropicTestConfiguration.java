/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.anthropic;

import org.springframework.boot.SpringBootConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * Context configuration for Anthropic Java SDK tests.
 *
 * @author Soby Chacko
 */
@SpringBootConfiguration
public class AnthropicTestConfiguration {

	@Bean
	public AnthropicChatModel anthropicChatModel() {
		return AnthropicChatModel.builder().build();
	}

}
