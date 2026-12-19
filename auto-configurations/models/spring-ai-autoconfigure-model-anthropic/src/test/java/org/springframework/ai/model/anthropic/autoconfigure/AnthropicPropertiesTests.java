/*
 * Copyright 2023-present the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.springframework.ai.model.anthropic.autoconfigure;

import com.anthropic.models.messages.Metadata;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.ThinkingConfigAdaptive;
import com.anthropic.models.messages.ThinkingConfigDisabled;
import com.anthropic.models.messages.ThinkingConfigEnabled;
import com.anthropic.models.messages.ThinkingConfigParam;
import com.anthropic.models.messages.ToolChoice;
import com.anthropic.models.messages.ToolChoiceAny;
import com.anthropic.models.messages.ToolChoiceTool;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.ai.anthropic.AnthropicChatModel;
import org.springframework.ai.model.tool.autoconfigure.ToolCallingAutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.PropertySource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit Tests for {@link AnthropicChatProperties} and
 * {@link AnthropicConnectionProperties}.
 *
 * @author Soby Chacko
 * @author Sebastien Deleuze
 * @author Bach Luu
 */
class AnthropicPropertiesTests {

	@ParameterizedTest
	@ValueSource(strings = { "temperature=1.0", "top-p=1.0", "top-k=1", "options.temperature=1.0", "options.top-p=1.0",
			"options.top-k=1" })
	void configuredSamplingOptionsAreIgnored(String property) {
		new ApplicationContextRunner()
			.withPropertyValues("spring.ai.anthropic.api-key=test-key", "spring.ai.anthropic.chat." + property)
			.withConfiguration(
					AutoConfigurations.of(AnthropicChatAutoConfiguration.class, ToolCallingAutoConfiguration.class))
			.run(context -> {
				assertThat(context).hasNotFailed();
				assertThat(context).hasSingleBean(AnthropicChatModel.class);
			});
	}

	@Test
	void connectionProperties() {
		new ApplicationContextRunner()
			.withPropertyValues("spring.ai.anthropic.base-url=TEST_BASE_URL", "spring.ai.anthropic.api-key=abc123",
					"spring.ai.anthropic.custom-headers.test-header=test-value",
					"spring.ai.anthropic.chat.model=MODEL_XYZ")
			.withConfiguration(
					AutoConfigurations.of(AnthropicChatAutoConfiguration.class, ToolCallingAutoConfiguration.class))
			.run(context -> {
				var chatProperties = context.getBean(AnthropicChatProperties.class);
				var connectionProperties = context.getBean(AnthropicConnectionProperties.class);

				assertThat(connectionProperties.getApiKey()).isEqualTo("abc123");
				assertThat(connectionProperties.getBaseUrl()).isEqualTo("TEST_BASE_URL");
				assertThat(connectionProperties.getCustomHeaders()).containsEntry("test-header", "test-value");

				assertThat(chatProperties.toOptions().getModel()).isEqualTo("MODEL_XYZ");
			});
	}

	@Test
	void chatOptionsTest() {
		new ApplicationContextRunner()
			.withPropertyValues("spring.ai.anthropic.api-key=API_KEY", "spring.ai.anthropic.base-url=TEST_BASE_URL",
					"spring.ai.anthropic.chat.model=MODEL_XYZ", "spring.ai.anthropic.chat.max-tokens=123",
					"spring.ai.anthropic.chat.stop-sequences=boza,koza",
					"spring.ai.anthropic.chat.cache-options.multi-block-system-caching=true",
					"spring.ai.anthropic.chat.http-headers.foo=bar")
			.withConfiguration(
					AutoConfigurations.of(AnthropicChatAutoConfiguration.class, ToolCallingAutoConfiguration.class))
			.run(context -> {
				var chatProperties = context.getBean(AnthropicChatProperties.class);
				var connectionProperties = context.getBean(AnthropicConnectionProperties.class);

				assertThat(connectionProperties.getBaseUrl()).isEqualTo("TEST_BASE_URL");
				assertThat(connectionProperties.getApiKey()).isEqualTo("API_KEY");
				assertThat(chatProperties.toOptions().getModel()).isEqualTo("MODEL_XYZ");
				assertThat(chatProperties.toOptions().getMaxTokens()).isEqualTo(123);
				assertThat(chatProperties.toOptions().getStopSequences()).contains("boza", "koza");
				assertThat(chatProperties.toOptions().getCacheOptions().isMultiBlockSystemCaching()).isTrue();
				assertThat(chatProperties.toOptions().getHttpHeaders()).containsEntry("foo", "bar");
			});
	}

	@Test
	void webSearchToolProperties() {
		new ApplicationContextRunner()
			.withPropertyValues("spring.ai.anthropic.api-key=API_KEY",
					"spring.ai.anthropic.chat.web-search-tool.max-uses=5",
					"spring.ai.anthropic.chat.web-search-tool.allowed-domains=docs.spring.io,github.com",
					"spring.ai.anthropic.chat.web-search-tool.blocked-domains=example.com",
					"spring.ai.anthropic.chat.web-search-tool.user-location.city=San Francisco",
					"spring.ai.anthropic.chat.web-search-tool.user-location.country=US",
					"spring.ai.anthropic.chat.web-search-tool.user-location.region=California",
					"spring.ai.anthropic.chat.web-search-tool.user-location.timezone=America/Los_Angeles")
			.withConfiguration(
					AutoConfigurations.of(AnthropicChatAutoConfiguration.class, ToolCallingAutoConfiguration.class))
			.run(context -> {
				var chatProperties = context.getBean(AnthropicChatProperties.class);
				var webSearch = chatProperties.toOptions().getWebSearchTool();

				assertThat(webSearch).isNotNull();
				assertThat(webSearch.getMaxUses()).isEqualTo(5);
				assertThat(webSearch.getAllowedDomains()).containsExactly("docs.spring.io", "github.com");
				assertThat(webSearch.getBlockedDomains()).containsExactly("example.com");
				assertThat(webSearch.getUserLocation()).isNotNull();
				assertThat(webSearch.getUserLocation().city()).isEqualTo("San Francisco");
				assertThat(webSearch.getUserLocation().country()).isEqualTo("US");
				assertThat(webSearch.getUserLocation().region()).isEqualTo("California");
				assertThat(webSearch.getUserLocation().timezone()).isEqualTo("America/Los_Angeles");
			});
	}

	@Test
	void thinkingProperties() {
		contextRunner()
			.withPropertyValues("spring.ai.anthropic.chat.thinking.type=enabled",
					"spring.ai.anthropic.chat.thinking.budget-tokens=2048",
					"spring.ai.anthropic.chat.thinking.display=omitted")
			.run(context -> assertThat(context.getBean(AnthropicChatProperties.class).toOptions().getThinking())
				.isEqualTo(ThinkingConfigParam.ofEnabled(ThinkingConfigEnabled.builder()
					.budgetTokens(2048)
					.display(ThinkingConfigEnabled.Display.OMITTED)
					.build())));
	}

	@Test
	void adaptiveThinkingProperties() {
		contextRunner()
			.withPropertyValues("spring.ai.anthropic.chat.thinking.type=adaptive",
					"spring.ai.anthropic.chat.thinking.display=summarized")
			.run(context -> assertThat(context.getBean(AnthropicChatProperties.class).toOptions().getThinking())
				.isEqualTo(ThinkingConfigParam.ofAdaptive(
						ThinkingConfigAdaptive.builder().display(ThinkingConfigAdaptive.Display.SUMMARIZED).build())));
	}

	@Test
	void disabledThinkingProperties() {
		contextRunner().withPropertyValues("spring.ai.anthropic.chat.thinking.type=disabled")
			.run(context -> assertThat(context.getBean(AnthropicChatProperties.class).toOptions().getThinking())
				.isEqualTo(ThinkingConfigParam.ofDisabled(ThinkingConfigDisabled.builder().build())));
	}

	@Test
	void enabledThinkingRequiresBudgetTokens() {
		contextRunner().withPropertyValues("spring.ai.anthropic.chat.thinking.type=enabled").run(context -> {
			assertThat(context).hasFailed();
			assertThat(context.getStartupFailure()).hasRootCauseMessage(
					"spring.ai.anthropic.chat.thinking.budget-tokens must be set when the thinking type is enabled");
		});
	}

	@Test
	void toolChoiceProperties() {
		contextRunner()
			.withPropertyValues("spring.ai.anthropic.chat.tool-choice.type=tool",
					"spring.ai.anthropic.chat.tool-choice.name=getCurrentWeather")
			.run(context -> assertThat(context.getBean(AnthropicChatProperties.class).toOptions().getToolChoice())
				.isEqualTo(ToolChoice.ofTool(ToolChoiceTool.builder().name("getCurrentWeather").build())));
	}

	@Test
	void toolChoiceWithoutToolName() {
		contextRunner().withPropertyValues("spring.ai.anthropic.chat.tool-choice.type=any")
			.run(context -> assertThat(context.getBean(AnthropicChatProperties.class).toOptions().getToolChoice())
				.isEqualTo(ToolChoice.ofAny(ToolChoiceAny.builder().build())));
	}

	@Test
	void toolChoiceOfATypeToolRequiresName() {
		contextRunner().withPropertyValues("spring.ai.anthropic.chat.tool-choice.type=tool").run(context -> {
			assertThat(context).hasFailed();
			assertThat(context.getStartupFailure()).hasRootCauseMessage(
					"spring.ai.anthropic.chat.tool-choice.name must be set when the tool choice type is tool");
		});
	}

	@Test
	void outputConfigProperties() {
		contextRunner().withPropertyValues("spring.ai.anthropic.chat.output-config.effort=xhigh")
			.run(context -> assertThat(context.getBean(AnthropicChatProperties.class).toOptions().getOutputConfig())
				.isEqualTo(OutputConfig.builder().effort(OutputConfig.Effort.XHIGH).build()));
	}

	@Test
	void metadataProperties() {
		contextRunner().withPropertyValues("spring.ai.anthropic.chat.metadata.user-id=user-42")
			.run(context -> assertThat(context.getBean(AnthropicChatProperties.class).toOptions().getMetadata())
				.isEqualTo(Metadata.builder().userId("user-42").build()));
	}

	@Test
	void deprecatedOptionsThinkingProperties() {
		contextRunner().withPropertyValues("spring.ai.anthropic.chat.options.thinking.type=disabled")
			.run(context -> assertThat(context.getBean(AnthropicChatProperties.class).toOptions().getThinking())
				.isEqualTo(ThinkingConfigParam.ofDisabled(ThinkingConfigDisabled.builder().build())));
	}

	@Test
	void propertySourceThatCannotListItsProperties() {
		// Spring Boot cannot rule out nested properties in such a source, such as a JNDI
		// one, so it binds every nested object of the chat properties.
		contextRunner().withInitializer(context -> context.getEnvironment()
			.getPropertySources()
			.addLast(new PropertySource<>("not-enumerable", new Object()) {

				@Override
				public @Nullable Object getProperty(String name) {
					return null;
				}

			})).run(context -> {
				assertThat(context).hasNotFailed();
				assertThat(context).hasSingleBean(AnthropicChatModel.class);
			});
	}

	@Test
	void connectionPoolMetricsDisabledByDefault() {
		new ApplicationContextRunner().withPropertyValues("spring.ai.anthropic.api-key=API_KEY")
			.withUserConfiguration(MeterRegistryConfiguration.class)
			.withConfiguration(
					AutoConfigurations.of(AnthropicChatAutoConfiguration.class, ToolCallingAutoConfiguration.class))
			.run(context -> {
				var chatProperties = context.getBean(AnthropicChatProperties.class);
				assertThat(chatProperties.isConnectionPoolMetricsEnabled()).isFalse();

				// MeterRegistry is present, but the property defaults to false, so no
				// okhttp.pool.* gauges should be bound by the auto-configured chat model.
				assertThat(context.getBean(AnthropicChatModel.class)).isNotNull();
				assertThat(poolGaugeCount(context.getBean(MeterRegistry.class))).isZero();
			});
	}

	@Test
	void connectionPoolMetricsBoundWhenEnabled() {
		new ApplicationContextRunner()
			.withPropertyValues("spring.ai.anthropic.api-key=API_KEY",
					"spring.ai.anthropic.chat.connection-pool-metrics-enabled=true")
			.withUserConfiguration(MeterRegistryConfiguration.class)
			.withConfiguration(
					AutoConfigurations.of(AnthropicChatAutoConfiguration.class, ToolCallingAutoConfiguration.class))
			.run(context -> {
				var chatProperties = context.getBean(AnthropicChatProperties.class);
				assertThat(chatProperties.isConnectionPoolMetricsEnabled()).isTrue();

				assertThat(context.getBean(AnthropicChatModel.class)).isNotNull();
				assertThat(poolGaugeCount(context.getBean(MeterRegistry.class))).isGreaterThan(0);
			});
	}

	@Test
	void chatCompletionDisabled() {
		// Enabled by default
		new ApplicationContextRunner().withPropertyValues("spring.ai.anthropic.api-key=API_KEY")
			.withConfiguration(
					AutoConfigurations.of(AnthropicChatAutoConfiguration.class, ToolCallingAutoConfiguration.class))
			.run(context -> {
				assertThat(context.getBeansOfType(AnthropicChatProperties.class)).isNotEmpty();
				assertThat(context.getBeansOfType(AnthropicChatModel.class)).isNotEmpty();
			});

		// Explicitly enable
		new ApplicationContextRunner()
			.withPropertyValues("spring.ai.anthropic.api-key=API_KEY", "spring.ai.model.chat=anthropic")
			.withConfiguration(
					AutoConfigurations.of(AnthropicChatAutoConfiguration.class, ToolCallingAutoConfiguration.class))
			.run(context -> {
				assertThat(context.getBeansOfType(AnthropicChatProperties.class)).isNotEmpty();
				assertThat(context.getBeansOfType(AnthropicChatModel.class)).isNotEmpty();
			});

		// Explicitly disable
		new ApplicationContextRunner().withPropertyValues("spring.ai.model.chat=none")
			.withConfiguration(AutoConfigurations.of(AnthropicChatAutoConfiguration.class))
			.run(context -> assertThat(context.getBeansOfType(AnthropicChatModel.class)).isEmpty());
	}

	private static ApplicationContextRunner contextRunner() {
		return new ApplicationContextRunner().withPropertyValues("spring.ai.anthropic.api-key=API_KEY")
			.withConfiguration(
					AutoConfigurations.of(AnthropicChatAutoConfiguration.class, ToolCallingAutoConfiguration.class));
	}

	private static long poolGaugeCount(MeterRegistry registry) {
		return registry.getMeters()
			.stream()
			.map(meter -> meter.getId().getName())
			.filter(name -> name.startsWith("okhttp.pool"))
			.count();
	}

	@Configuration(proxyBeanMethods = false)
	static class MeterRegistryConfiguration {

		@Bean
		MeterRegistry meterRegistry() {
			return new SimpleMeterRegistry();
		}

	}

}
