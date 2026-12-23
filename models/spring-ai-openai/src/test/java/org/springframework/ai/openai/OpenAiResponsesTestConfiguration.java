/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.openai;

import org.springframework.ai.openai.responses.OpenAiResponsesChatModel;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * Context configuration for OpenAI Java SDK tests that use Responses API
 *
 * @author Dimitar Proynov
 */
@TestConfiguration
public class OpenAiResponsesTestConfiguration {

	@Bean
	public OpenAiResponsesChatModel openAiResponsesChatModel() {
		return OpenAiResponsesChatModel.builder().build();
	}

}
