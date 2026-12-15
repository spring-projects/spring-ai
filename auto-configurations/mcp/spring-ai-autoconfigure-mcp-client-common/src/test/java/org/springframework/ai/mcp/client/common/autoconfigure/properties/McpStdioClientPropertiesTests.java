/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.client.common.autoconfigure.properties;

import org.junit.jupiter.api.Test;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

/**
 * Tests for {@link McpStdioClientProperties}.
 */
class McpStdioClientPropertiesTests {

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withUserConfiguration(TestConfiguration.class);

	@Test
	void stdioConnectionWithoutArgsUsesNoArguments() {
		this.contextRunner.withPropertyValues("spring.ai.mcp.client.stdio.connections.server1.command=echo")
			.run(context -> {
				McpStdioClientProperties properties = context.getBean(McpStdioClientProperties.class);

				assertThatCode(properties::toServerParameters).doesNotThrowAnyException();
				assertThat(properties.toServerParameters()).containsKey("server1");
			});
	}

	@Configuration(proxyBeanMethods = false)
	@EnableConfigurationProperties(McpStdioClientProperties.class)
	static class TestConfiguration {

	}

}
