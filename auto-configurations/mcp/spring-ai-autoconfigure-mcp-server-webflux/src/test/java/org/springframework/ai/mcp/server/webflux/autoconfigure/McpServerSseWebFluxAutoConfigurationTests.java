/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.server.webflux.autoconfigure;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.ai.mcp.server.common.autoconfigure.McpServerJsonMapperAutoConfiguration;
import org.springframework.ai.mcp.server.common.autoconfigure.properties.McpServerProperties;
import org.springframework.ai.mcp.server.webflux.transport.WebFluxSseServerTransportProvider;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.server.RouterFunction;

import static org.assertj.core.api.Assertions.assertThat;

class McpServerSseWebFluxAutoConfigurationTests {

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withConfiguration(AutoConfigurations.of(McpServerSseWebFluxAutoConfiguration.class,
				McpServerJsonMapperAutoConfiguration.class, TestConfiguration.class));

	@Test
	void shouldConfigureWebFluxTransportWithCustomJsonMapper() {
		this.contextRunner.run(context -> {
			assertThat(context).hasSingleBean(WebFluxSseServerTransportProvider.class);
			assertThat(context).hasSingleBean(RouterFunction.class);
			assertThat(context).hasSingleBean(McpServerProperties.class);

			JsonMapper jsonMapper = context.getBean("mcpServerJsonMapper", JsonMapper.class);

			// Verify that the JsonMapper is configured to ignore unknown properties

			assertThat(jsonMapper.isEnabled(tools.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES))
				.isFalse();

			// Test with a JSON payload containing unknown fields
			// CHECKSTYLE:OFF
			String jsonWithUnknownField = """
					{
					    "tools": ["tool1", "tool2"],
					    "name": "test",
					    "unknownField": "value"
					}
					""";
			// CHECKSTYLE:ON

			// This should not throw an exception
			TestMessage message = jsonMapper.readValue(jsonWithUnknownField, TestMessage.class);
			assertThat(message.getName()).isEqualTo("test");
		});
	}

	// Test configuration to enable McpServerProperties
	@Configuration
	@EnableConfigurationProperties(McpServerProperties.class)
	static class TestConfiguration {

	}

	// Test class to simulate the actual message structure
	static class TestMessage {

		private String name;

		public String getName() {
			return this.name;
		}

		public void setName(String name) {
			this.name = name;
		}

	}

}
