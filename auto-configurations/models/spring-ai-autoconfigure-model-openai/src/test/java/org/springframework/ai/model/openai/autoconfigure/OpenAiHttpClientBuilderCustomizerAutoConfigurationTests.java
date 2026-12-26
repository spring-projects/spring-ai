/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.openai.autoconfigure;

import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import org.springframework.ai.model.tool.autoconfigure.ToolCallingAutoConfiguration;
import org.springframework.ai.openai.http.okhttp.OpenAiHttpClientBuilderCustomizer;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that {@link OpenAiHttpClientBuilderCustomizer} beans declared in the
 * application context are picked up by each OpenAI model auto-configuration.
 */
class OpenAiHttpClientBuilderCustomizerAutoConfigurationTests {

	private static final String COMMON_PROPS = "spring.ai.openai.api-key=test-key";

	@Test
	void customizerIsAppliedToChatModel() {
		AtomicInteger invocations = new AtomicInteger();
		new ApplicationContextRunner().withPropertyValues(COMMON_PROPS)
			.withConfiguration(
					AutoConfigurations.of(OpenAiChatAutoConfiguration.class, ToolCallingAutoConfiguration.class))
			.withBean(OpenAiHttpClientBuilderCustomizer.class, () -> builder -> invocations.incrementAndGet())
			.run(context -> assertThat(invocations.get())
				.as("customizer must be called at least once when chat model is created")
				.isPositive());
	}

	@Test
	void customizerIsAppliedToEmbeddingModel() {
		AtomicInteger invocations = new AtomicInteger();
		new ApplicationContextRunner().withPropertyValues(COMMON_PROPS)
			.withConfiguration(AutoConfigurations.of(OpenAiEmbeddingAutoConfiguration.class))
			.withBean(OpenAiHttpClientBuilderCustomizer.class, () -> builder -> invocations.incrementAndGet())
			.run(context -> assertThat(invocations.get()).isPositive());
	}

	@Test
	void multipleCustomizersAreAllApplied() {
		AtomicInteger invocations = new AtomicInteger();
		new ApplicationContextRunner().withPropertyValues(COMMON_PROPS)
			.withConfiguration(
					AutoConfigurations.of(OpenAiChatAutoConfiguration.class, ToolCallingAutoConfiguration.class))
			.withBean("first", OpenAiHttpClientBuilderCustomizer.class, () -> builder -> invocations.incrementAndGet())
			.withBean("second", OpenAiHttpClientBuilderCustomizer.class, () -> builder -> invocations.incrementAndGet())
			.run(context -> assertThat(invocations.get()).as("both customizers must be applied")
				.isGreaterThanOrEqualTo(2));
	}

	@Test
	void noCustomizerBeanIsToleratedGracefully() {
		new ApplicationContextRunner().withPropertyValues(COMMON_PROPS)
			.withConfiguration(
					AutoConfigurations.of(OpenAiChatAutoConfiguration.class, ToolCallingAutoConfiguration.class))
			.run(context -> assertThat(context).hasNotFailed());
	}

}
