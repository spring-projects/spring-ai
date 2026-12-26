/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.server.webmvc.autoconfigure;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import io.modelcontextprotocol.server.McpSyncServer;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.ai.mcp.customizer.McpServerCustomizer;
import org.springframework.ai.mcp.server.common.autoconfigure.McpServerAutoConfiguration;
import org.springframework.ai.mcp.server.common.autoconfigure.McpServerJsonMapperAutoConfiguration;
import org.springframework.ai.mcp.server.common.autoconfigure.properties.McpServerSseProperties;
import org.springframework.ai.mcp.server.webmvc.transport.WebMvcSseServerTransportProvider;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.util.ReflectionUtils;
import org.springframework.web.context.support.StandardServletEnvironment;
import org.springframework.web.servlet.function.RouterFunction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockingDetails;

class McpServerSseWebMvcAutoConfigurationIT {

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withConfiguration(AutoConfigurations.of(McpServerSseWebMvcAutoConfiguration.class,
				McpServerAutoConfiguration.class, McpServerJsonMapperAutoConfiguration.class));

	@Test
	void defaultConfiguration() {
		this.contextRunner.run(context -> {
			assertThat(context).hasSingleBean(WebMvcSseServerTransportProvider.class);
			assertThat(context).hasSingleBean(RouterFunction.class);

			McpServerSseProperties sseProperties = context.getBean(McpServerSseProperties.class);
			assertThat(sseProperties.getBaseUrl()).isEqualTo("");
			assertThat(sseProperties.getSseEndpoint()).isEqualTo("/sse");
			assertThat(sseProperties.getSseMessageEndpoint()).isEqualTo("/mcp/message");
			assertThat(sseProperties.getKeepAliveInterval()).isNull();

		});
	}

	@Test
	void endpointConfiguration() {
		this.contextRunner
			.withPropertyValues("spring.ai.mcp.server.base-url=http://localhost:8080",
					"spring.ai.mcp.server.sse-endpoint=/events",
					"spring.ai.mcp.server.sse-message-endpoint=/api/mcp/message")
			.run(context -> {
				McpServerSseProperties sseProperties = context.getBean(McpServerSseProperties.class);
				assertThat(sseProperties.getBaseUrl()).isEqualTo("http://localhost:8080");
				assertThat(sseProperties.getSseEndpoint()).isEqualTo("/events");
				assertThat(sseProperties.getSseMessageEndpoint()).isEqualTo("/api/mcp/message");

				// Verify the server is configured with the endpoints
				McpSyncServer server = context.getBean(McpSyncServer.class);
				assertThat(server).isNotNull();
			});
	}

	@Test
	void jsonMapperConfiguration() {
		this.contextRunner.withBean(JsonMapper.class, JsonMapper::new).run(context -> {
			assertThat(context).hasSingleBean(WebMvcSseServerTransportProvider.class);
			assertThat(context).hasSingleBean(RouterFunction.class);
		});
	}

	@Test
	void stdioEnabledConfiguration() {
		this.contextRunner.withPropertyValues("spring.ai.mcp.server.stdio=true")
			.run(context -> assertThat(context).doesNotHaveBean(WebMvcSseServerTransportProvider.class));
	}

	@Test
	void serverDisableConfiguration() {
		this.contextRunner.withPropertyValues("spring.ai.mcp.server.enabled=false").run(context -> {
			assertThat(context).doesNotHaveBean(WebMvcSseServerTransportProvider.class);
			assertThat(context).doesNotHaveBean(RouterFunction.class);
		});
	}

	@Test
	void serverBaseUrlConfiguration() {
		this.contextRunner.withPropertyValues("spring.ai.mcp.server.base-url=/test")
			.run(context -> assertThat(context.getBean(WebMvcSseServerTransportProvider.class)).extracting("baseUrl")
				.isEqualTo("/test"));
	}

	@Test
	void servletEnvironmentConfiguration() {
		new ApplicationContextRunner(() -> new AnnotationConfigApplicationContext() {
			@Override
			public ConfigurableEnvironment getEnvironment() {
				return new StandardServletEnvironment();
			}
		}).withConfiguration(AutoConfigurations.of(McpServerSseWebMvcAutoConfiguration.class,
				McpServerAutoConfiguration.class, McpServerJsonMapperAutoConfiguration.class))
			.run(context -> {
				var mcpSyncServer = context.getBean(McpSyncServer.class);
				var field = ReflectionUtils.findField(McpSyncServer.class, "immediateExecution");
				field.setAccessible(true);
				assertThat(field.getBoolean(mcpSyncServer)).isTrue();
			});
	}

	@Test
	void routerFunctionIsCreatedFromProvider() {
		this.contextRunner.run(context -> {
			assertThat(context).hasSingleBean(RouterFunction.class);
			assertThat(context).hasSingleBean(WebMvcSseServerTransportProvider.class);

			// Verify that the RouterFunction is created from the provider
			WebMvcSseServerTransportProvider serverTransport = context.getBean(WebMvcSseServerTransportProvider.class);
			RouterFunction<?> routerFunction = context.getBean(RouterFunction.class);
			assertThat(routerFunction).isNotNull().isEqualTo(serverTransport.getRouterFunction());
		});
	}

	@Test
	void routerFunctionIsCustom() {
		this.contextRunner
			.withBean("webMvcSseServerRouterFunction", RouterFunction.class, () -> mock(RouterFunction.class))
			.run(context -> {
				assertThat(context).hasSingleBean(RouterFunction.class);

				RouterFunction<?> routerFunction = context.getBean(RouterFunction.class);
				assertThat(mockingDetails(routerFunction).isMock()).isTrue();
			});
	}

	@Test
	void multipleCustomizersAreAppliedInOrder() {
		this.contextRunner.withUserConfiguration(OrderedCustomizersConfiguration.class)
			.run(context -> assertThat(context.getBean("customizerInvocations", List.class)).containsExactly("first",
					"second"));
	}

	@Configuration
	static class OrderedCustomizersConfiguration {

		@Bean
		List<String> customizerInvocations() {
			return new CopyOnWriteArrayList<>();
		}

		// Declared before "first" so that only @Order can make it run last.
		@Bean
		@Order(2)
		McpServerCustomizer<WebMvcSseServerTransportProvider.Builder> secondCustomizer(
				List<String> customizerInvocations) {
			return builder -> customizerInvocations.add("second");
		}

		@Bean
		@Order(1)
		McpServerCustomizer<WebMvcSseServerTransportProvider.Builder> firstCustomizer(
				List<String> customizerInvocations) {
			return builder -> customizerInvocations.add("first");
		}

	}

}
