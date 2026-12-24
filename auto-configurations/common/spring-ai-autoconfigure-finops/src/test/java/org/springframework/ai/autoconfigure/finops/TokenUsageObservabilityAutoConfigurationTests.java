/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.autoconfigure.finops;

import java.util.List;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ChatClientBuilderCustomizer;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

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

	@Test
	void recordsUsageForCallsMadeThroughCustomizedChatClient() {
		ChatModel chatModel = mock(ChatModel.class);
		given(chatModel.getOptions()).willReturn(ChatOptions.builder().build());
		given(chatModel.call(any(Prompt.class)))
			.willReturn(new ChatResponse(List.of(new Generation(new AssistantMessage("hello"))),
					ChatResponseMetadata.builder().model("test-model").usage(new DefaultUsage(10, 5)).build()));

		this.contextRunner.withUserConfiguration(MeterRegistryConfiguration.class)
			.withPropertyValues("spring.ai.finops.enabled=true")
			.run(context -> {
				ChatClient.Builder builder = ChatClient.builder(chatModel);
				context.getBean(ChatClientBuilderCustomizer.class).customize(builder);

				assertThat(builder.build().prompt("hi").call().content()).isEqualTo("hello");

				assertThat(context.getBean(SimpleMeterRegistry.class)
					.find(TokenUsageMeteringAdvisor.METRIC_TOKEN_USAGE)
					.tag("ai.token.type", "total")
					.counter()).isNotNull().extracting(Counter::count).isEqualTo(15.0);
			});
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
