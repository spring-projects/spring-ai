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

package org.springframework.ai.mcp.server.webmvc.autoconfigure;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import io.modelcontextprotocol.json.jackson3.JacksonMcpJsonMapper;
import io.modelcontextprotocol.server.McpStatelessServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.Tool;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.ai.mcp.customizer.McpServerCustomizer;
import org.springframework.ai.mcp.server.common.autoconfigure.McpServerJsonMapperAutoConfiguration;
import org.springframework.ai.mcp.server.common.autoconfigure.McpServerStatelessAutoConfiguration;
import org.springframework.ai.mcp.server.webmvc.transport.WebMvcStatelessServerTransport;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.function.RouterFunction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockingDetails;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class McpServerStatelessWebMvcAutoConfigurationIT {

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withPropertyValues("spring.ai.mcp.server.protocol=STATELESS")
		.withConfiguration(AutoConfigurations.of(McpServerStatelessWebMvcAutoConfiguration.class,
				McpServerJsonMapperAutoConfiguration.class));

	@Test
	void defaultConfiguration() {
		this.contextRunner.run(context -> {
			assertThat(context).hasSingleBean(WebMvcStatelessServerTransport.class);
			assertThat(context).hasSingleBean(RouterFunction.class);
		});
	}

	@Test
	void jsonMapperConfiguration() {
		this.contextRunner.withBean(JsonMapper.class, JsonMapper::new).run(context -> {
			assertThat(context).hasSingleBean(WebMvcStatelessServerTransport.class);
			assertThat(context).hasSingleBean(RouterFunction.class);
		});
	}

	@Test
	void serverDisableConfiguration() {
		this.contextRunner.withPropertyValues("spring.ai.mcp.server.enabled=false").run(context -> {
			assertThat(context).doesNotHaveBean(WebMvcStatelessServerTransport.class);
			assertThat(context).doesNotHaveBean(RouterFunction.class);
		});
	}

	@Test
	void serverBaseUrlConfiguration() {
		this.contextRunner.withPropertyValues("spring.ai.mcp.server.streamable-http.mcp-endpoint=/test")
			.run(context -> assertThat(context.getBean(WebMvcStatelessServerTransport.class)).extracting("mcpEndpoint")
				.isEqualTo("/test"));
	}

	@Test
	void keepAliveIntervalConfiguration() {
		this.contextRunner.withPropertyValues("spring.ai.mcp.server.streamable-http.keep-alive-interval=PT30S")
			.run(context -> {
				assertThat(context).hasSingleBean(WebMvcStatelessServerTransport.class);
				assertThat(context).hasSingleBean(RouterFunction.class);
			});
	}

	@Test
	void disallowDeleteConfiguration() {
		this.contextRunner.withPropertyValues("spring.ai.mcp.server.streamable-http.disallow-delete=true")
			.run(context -> {
				assertThat(context).hasSingleBean(WebMvcStatelessServerTransport.class);
				assertThat(context).hasSingleBean(RouterFunction.class);
			});
	}

	@Test
	void disallowDeleteFalseConfiguration() {
		this.contextRunner.withPropertyValues("spring.ai.mcp.server.streamable-http.disallow-delete=false")
			.run(context -> {
				assertThat(context).hasSingleBean(WebMvcStatelessServerTransport.class);
				assertThat(context).hasSingleBean(RouterFunction.class);
			});
	}

	@Test
	void customjsonMapperIsUsed() {
		JsonMapper customJsonMapper = new JsonMapper();
		this.contextRunner.withBean("customJsonMapper", JsonMapper.class, () -> customJsonMapper).run(context -> {
			assertThat(context).hasSingleBean(WebMvcStatelessServerTransport.class);
			assertThat(context).hasSingleBean(RouterFunction.class);
			// Verify the custom JsonMapper is used
			assertThat(context.getBean(JsonMapper.class)).isSameAs(customJsonMapper);
		});
	}

	@Test
	void conditionalOnClassPresent() {
		this.contextRunner.run(context -> {
			// Verify that the configuration is loaded when required classes are present
			assertThat(context).hasSingleBean(WebMvcStatelessServerTransport.class);
			assertThat(context).hasSingleBean(RouterFunction.class);
		});
	}

	@Test
	void conditionalOnMissingBeanWorks() {
		// Test that @ConditionalOnMissingBean works by providing a custom bean
		this.contextRunner
			.withBean("customWebMvcProvider", WebMvcStatelessServerTransport.class,
					() -> WebMvcStatelessServerTransport.builder()
						.jsonMapper(new JacksonMcpJsonMapper(new JsonMapper()))
						.messageEndpoint("/custom")
						.build())
			.run(context -> {
				assertThat(context).hasSingleBean(WebMvcStatelessServerTransport.class);
				// Should use the custom bean, not create a new one
				WebMvcStatelessServerTransport provider = context.getBean(WebMvcStatelessServerTransport.class);
				assertThat(provider).extracting("mcpEndpoint").isEqualTo("/custom");
			});
	}

	@Test
	void routerFunctionIsCreatedFromProvider() {
		this.contextRunner.run(context -> {
			assertThat(context).hasSingleBean(RouterFunction.class);
			assertThat(context).hasSingleBean(WebMvcStatelessServerTransport.class);

			// Verify that the RouterFunction is created from the provider
			WebMvcStatelessServerTransport serverTransport = context.getBean(WebMvcStatelessServerTransport.class);
			RouterFunction<?> routerFunction = context.getBean(RouterFunction.class);
			assertThat(routerFunction).isNotNull().isEqualTo(serverTransport.getRouterFunction());
		});
	}

	@Test
	void routerFunctionIsCustom() {
		this.contextRunner
			.withBean("webMvcStatelessServerRouterFunction", RouterFunction.class, () -> mock(RouterFunction.class))
			.run(context -> {
				assertThat(context).hasSingleBean(RouterFunction.class);

				RouterFunction<?> routerFunction = context.getBean(RouterFunction.class);
				assertThat(mockingDetails(routerFunction).isMock()).isTrue();
			});
	}

	@Test
	void allPropertiesConfiguration() {
		this.contextRunner
			.withPropertyValues("spring.ai.mcp.server.streamable-http.mcp-endpoint=/custom-endpoint",
					"spring.ai.mcp.server.streamable-http.disallow-delete=true")
			.run(context -> {
				WebMvcStatelessServerTransport provider = context.getBean(WebMvcStatelessServerTransport.class);
				assertThat(provider).extracting("mcpEndpoint").isEqualTo("/custom-endpoint");
				// Verify beans are created successfully with all properties
				assertThat(context).hasSingleBean(WebMvcStatelessServerTransport.class);
				assertThat(context).hasSingleBean(RouterFunction.class);
			});
	}

	@Test
	void enabledPropertyDefaultsToTrue() {
		// Test that when enabled property is not set, it defaults to true (matchIfMissing
		// = true)
		this.contextRunner.run(context -> {
			assertThat(context).hasSingleBean(WebMvcStatelessServerTransport.class);
			assertThat(context).hasSingleBean(RouterFunction.class);
		});
	}

	@Test
	void enabledPropertyExplicitlyTrue() {
		this.contextRunner.withPropertyValues("spring.ai.mcp.server.streamable-http.enabled=true").run(context -> {
			assertThat(context).hasSingleBean(WebMvcStatelessServerTransport.class);
			assertThat(context).hasSingleBean(RouterFunction.class);
		});
	}

	@Test
	void multipleCustomizersAreAppliedInOrder() {
		this.contextRunner.withUserConfiguration(OrderedCustomizersConfiguration.class)
			.run(context -> assertThat(context.getBean("customizerInvocations", List.class)).containsExactly("first",
					"second"));
	}

	@Test
	void toolCallPreservesExplicitNullArgumentsAndResponse() {
		this.contextRunner.withConfiguration(AutoConfigurations.of(McpServerStatelessAutoConfiguration.class))
			.withUserConfiguration(PatchToolConfiguration.class)
			.run(context -> {
				var transport = context.getBean(WebMvcStatelessServerTransport.class);
				var response = MockMvcBuilders.routerFunctions(transport.getRouterFunction())
					.build()
					.perform(post("/mcp").contentType(MediaType.APPLICATION_JSON)
						.accept(MediaType.APPLICATION_JSON, MediaType.TEXT_EVENT_STREAM)
						.content("""
								{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{
									"name":"patch","arguments":{"body":{"has_batteries":false,"battery":null}}}}
								"""))
					.andExpect(status().isOk())
					.andReturn()
					.getResponse()
					.getContentAsString();
				var result = JsonMapper.shared().readTree(response).path("result");
				assertThat(result.path("structuredContent")).isEqualTo(JsonMapper.shared().readTree("""
						{"retainedFalse":true,"retainedNull":true,"retainedAbsence":true,"responseNull":null}
						"""));
			});
	}

	@Configuration
	static class PatchToolConfiguration {

		@Bean
		List<SyncToolSpecification> patchTool() {
			return List.of(SyncToolSpecification.builder()
				.tool(Tool.builder("patch", Map.of("type", "object")).build())
				.callHandler((exchange, request) -> {
					var body = (Map<?, ?>) request.arguments().get("body");
					var result = new LinkedHashMap<String, Object>();
					result.put("retainedFalse", Boolean.FALSE.equals(body.get("has_batteries")));
					result.put("retainedNull", body.containsKey("battery") && body.get("battery") == null);
					result.put("retainedAbsence", !body.containsKey("manufacturer"));
					result.put("responseNull", null);
					return CallToolResult.builder().structuredContent(result).build();
				})
				.build());
		}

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
		McpServerCustomizer<WebMvcStatelessServerTransport.Builder> secondCustomizer(
				List<String> customizerInvocations) {
			return builder -> customizerInvocations.add("second");
		}

		@Bean
		@Order(1)
		McpServerCustomizer<WebMvcStatelessServerTransport.Builder> firstCustomizer(
				List<String> customizerInvocations) {
			return builder -> customizerInvocations.add("first");
		}

	}

}
