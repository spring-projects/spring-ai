/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.autoconfigure.finops;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import org.springframework.ai.chat.client.ChatClientBuilderCustomizer;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link TokenUsageObservabilityAutoConfiguration}.
 */
class TokenUsageObservabilityAutoConfigurationTests {

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withConfiguration(AutoConfigurations.of(TokenUsageObservabilityAutoConfiguration.class));

	@Test
	void disabledByDefault() {
		this.contextRunner.withUserConfiguration(MeterRegistryConfiguration.class)
			.run(context -> assertThat(context).doesNotHaveBean(TokenUsageMeteringAdvisor.class)
				.doesNotHaveBean(ChatClientBuilderCustomizer.class));
	}

	@Test
	void enabledWhenPropertySetAndMeterRegistryPresent() {
		this.contextRunner.withUserConfiguration(MeterRegistryConfiguration.class)
			.withPropertyValues("spring.ai.finops.enabled=true")
			.run(context -> assertThat(context).hasSingleBean(TokenUsageMeteringAdvisor.class)
				.hasSingleBean(ChatClientBuilderCustomizer.class)
				.hasSingleBean(FinOpsProperties.class));
	}

	@Test
	void notEnabledWithoutMeterRegistry() {
		this.contextRunner.withPropertyValues("spring.ai.finops.enabled=true")
			.run(context -> assertThat(context).doesNotHaveBean(TokenUsageMeteringAdvisor.class));
	}

	@Test
	void backsOffWhenCustomAdvisorPresent() {
		this.contextRunner.withUserConfiguration(MeterRegistryConfiguration.class, CustomAdvisorConfiguration.class)
			.withPropertyValues("spring.ai.finops.enabled=true")
			.run(context -> assertThat(context).hasSingleBean(TokenUsageMeteringAdvisor.class)
				.hasBean("customAdvisor"));
	}

	@Configuration(proxyBeanMethods = false)
	static class MeterRegistryConfiguration {

		@Bean
		SimpleMeterRegistry meterRegistry() {
			return new SimpleMeterRegistry();
		}

	}

	@Configuration(proxyBeanMethods = false)
	static class CustomAdvisorConfiguration {

		@Bean
		TokenUsageMeteringAdvisor customAdvisor(SimpleMeterRegistry meterRegistry) {
			return new TokenUsageMeteringAdvisor(meterRegistry, new FinOpsProperties(true, 0.0, 0.0, 0.0));
		}

	}

}
