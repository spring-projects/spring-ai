/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.ollama.autoconfigure;

import org.junit.jupiter.api.Test;

import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author Christian Tzolov
 * @since 0.8.0
 */
public class OllamaChatAutoConfigurationTests {

	@Test
	public void propertiesTest() {

		new ApplicationContextRunner().withPropertyValues(
		// @formatter:off
				"spring.ai.ollama.base-url=TEST_BASE_URL",
				"spring.ai.ollama.chat.model=MODEL_XYZ",
				"spring.ai.ollama.chat.temperature=0.55",
				"spring.ai.ollama.chat.top-p=0.56",
				"spring.ai.ollama.chat.top-k=123",
				"spring.ai.ollama.chat.think=high")
			// @formatter:on

			.withConfiguration(BaseOllamaIT.ollamaAutoConfig(OllamaChatAutoConfiguration.class))
			.run(context -> {
				var chatProperties = context.getBean(OllamaChatProperties.class);
				var connectionProperties = context.getBean(OllamaConnectionProperties.class);

				assertThat(connectionProperties.getBaseUrl()).isEqualTo("TEST_BASE_URL");

				assertThat(chatProperties.getModel()).isEqualTo("MODEL_XYZ");

				assertThat(chatProperties.toOptions().getTemperature()).isEqualTo(0.55);
				assertThat(chatProperties.toOptions().getTopP()).isEqualTo(0.56);

				assertThat(chatProperties.toOptions().getTopK()).isEqualTo(123);

				assertThat(chatProperties.getThink()).isEqualTo(OllamaThinkProperties.HIGH);
				assertThat(chatProperties.toOptions().getThinkOption())
					.isEqualTo(org.springframework.ai.ollama.api.ThinkOption.ThinkLevel.HIGH);
			});
	}

}
