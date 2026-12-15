/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.google.genai.autoconfigure.chat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import org.springframework.ai.google.genai.GoogleGenAiChatModel;
import org.springframework.ai.model.tool.autoconfigure.ToolCallingAutoConfiguration;
import org.springframework.ai.retry.autoconfigure.SpringAiRetryAutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit Tests for Google GenAI auto configurations' conditional enabling of models.
 *
 * @author Ilayaperumal Gopinathan
 * @author Issam El-atif
 */
class GoogleGenAiModelConfigurationTests {

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner();

	@Test
	void chatModelActivationWithApiKey() {

		this.contextRunner
			.withConfiguration(AutoConfigurations.of(GoogleGenAiChatAutoConfiguration.class,
					SpringAiRetryAutoConfiguration.class, ToolCallingAutoConfiguration.class))
			.withPropertyValues("spring.ai.google.genai.api-key=test-key", "spring.ai.model.chat=none")
			.run(context -> {
				assertThat(context.getBeansOfType(GoogleGenAiChatProperties.class)).isEmpty();
				assertThat(context.getBeansOfType(GoogleGenAiChatModel.class)).isEmpty();
			});

		this.contextRunner
			.withConfiguration(AutoConfigurations.of(GoogleGenAiChatAutoConfiguration.class,
					SpringAiRetryAutoConfiguration.class, ToolCallingAutoConfiguration.class))
			.withPropertyValues("spring.ai.google.genai.api-key=test-key", "spring.ai.model.chat=google-genai")
			.run(context -> {
				assertThat(context.getBeansOfType(GoogleGenAiChatProperties.class)).isNotEmpty();
				assertThat(context.getBeansOfType(GoogleGenAiChatModel.class)).isNotEmpty();
			});
	}

	@Test
	@EnabledIfEnvironmentVariable(named = "GOOGLE_CLOUD_PROJECT", matches = ".+")
	@EnabledIfEnvironmentVariable(named = "GOOGLE_CLOUD_LOCATION", matches = ".+")
	void chatModelActivationWithVertexAi() {

		this.contextRunner
			.withConfiguration(AutoConfigurations.of(GoogleGenAiChatAutoConfiguration.class,
					SpringAiRetryAutoConfiguration.class, ToolCallingAutoConfiguration.class))
			.withPropertyValues("spring.ai.google.genai.project-id=test-project",
					"spring.ai.google.genai.location=us-central1", "spring.ai.model.chat=none")
			.run(context -> {
				assertThat(context.getBeansOfType(GoogleGenAiChatProperties.class)).isEmpty();
				assertThat(context.getBeansOfType(GoogleGenAiChatModel.class)).isEmpty();
			});

		this.contextRunner
			.withConfiguration(AutoConfigurations.of(GoogleGenAiChatAutoConfiguration.class,
					SpringAiRetryAutoConfiguration.class, ToolCallingAutoConfiguration.class))
			.withPropertyValues("spring.ai.google.genai.project-id=test-project",
					"spring.ai.google.genai.location=us-central1", "spring.ai.model.chat=google-genai")
			.run(context -> {
				assertThat(context.getBeansOfType(GoogleGenAiChatProperties.class)).isNotEmpty();
				assertThat(context.getBeansOfType(GoogleGenAiChatModel.class)).isNotEmpty();
			});
	}

	@Test
	void chatModelDefaultActivation() {
		// Tests that the model is activated by default when spring.ai.model.chat is not
		// set
		this.contextRunner
			.withConfiguration(AutoConfigurations.of(GoogleGenAiChatAutoConfiguration.class,
					SpringAiRetryAutoConfiguration.class, ToolCallingAutoConfiguration.class))
			.withPropertyValues("spring.ai.google.genai.api-key=test-key")
			.run(context -> {
				assertThat(context.getBeansOfType(GoogleGenAiChatProperties.class)).isNotEmpty();
				assertThat(context.getBeansOfType(GoogleGenAiChatModel.class)).isNotEmpty();
			});
	}

}
