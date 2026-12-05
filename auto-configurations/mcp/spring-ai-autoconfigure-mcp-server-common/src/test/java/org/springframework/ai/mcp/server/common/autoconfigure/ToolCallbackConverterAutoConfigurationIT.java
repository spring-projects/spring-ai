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

package org.springframework.ai.mcp.server.common.autoconfigure;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.IntStream;

import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.server.McpServerFeatures.AsyncToolSpecification;
import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import reactor.core.publisher.Flux;

import org.springframework.ai.mcp.SyncMcpToolCallback;
import org.springframework.ai.mcp.modern.client.AsyncModernMcpConnection;
import org.springframework.ai.mcp.modern.client.AsyncModernMcpToolCallback;
import org.springframework.ai.mcp.modern.client.AsyncModernMcpToolCallbackProvider;
import org.springframework.ai.mcp.modern.client.McpModernConnectionInfo;
import org.springframework.ai.mcp.modern.client.SyncModernMcpConnection;
import org.springframework.ai.mcp.modern.client.SyncModernMcpToolCallback;
import org.springframework.ai.mcp.modern.client.SyncModernMcpToolCallbackProvider;
import org.springframework.ai.mcp.server.common.autoconfigure.properties.McpServerProperties;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * Integration tests for {@link ToolCallbackConverterAutoConfiguration} and
 * {@link ToolCallbackConverterCondition}.
 *
 * @author Christian Tzolov
 */
public class ToolCallbackConverterAutoConfigurationIT {

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withConfiguration(AutoConfigurations.of(ToolCallbackConverterAutoConfiguration.class))
		.withPropertyValues("spring.ai.mcp.server.enabled=true", "spring.ai.mcp.server.expose-mcp-client-tools=true");

	@Test
	void defaultSyncToolsConfiguration() {
		this.contextRunner.withUserConfiguration(TestToolConfiguration.class).run(context -> {
			assertThat(context).hasSingleBean(ToolCallbackConverterAutoConfiguration.class);
			assertThat(context).hasBean("syncTools");

			@SuppressWarnings("unchecked")
			List<SyncToolSpecification> syncTools = (List<SyncToolSpecification>) context.getBean("syncTools");
			assertThat(syncTools).hasSize(1);
			assertThat(syncTools.get(0)).isNotNull();
		});
	}

	@Test
	void asyncToolsConfiguration() {
		this.contextRunner.withPropertyValues("spring.ai.mcp.server.type=ASYNC")
			.withUserConfiguration(TestToolConfiguration.class)
			.run(context -> {
				assertThat(context).hasSingleBean(ToolCallbackConverterAutoConfiguration.class);
				assertThat(context).hasBean("asyncTools");
				assertThat(context).doesNotHaveBean("syncTools");

				@SuppressWarnings("unchecked")
				List<AsyncToolSpecification> asyncTools = (List<AsyncToolSpecification>) context.getBean("asyncTools");
				assertThat(asyncTools).hasSize(1);
				assertThat(asyncTools.get(0)).isNotNull();
			});
	}

	@Test
	void toolCallbackProviderConfiguration() {
		this.contextRunner.withUserConfiguration(TestMcpToolCallbackProviderConfiguration.class).run(context -> {
			assertThat(context).hasSingleBean(ToolCallbackConverterAutoConfiguration.class);
			assertThat(context).hasBean("syncTools");

			@SuppressWarnings("unchecked")
			List<SyncToolSpecification> syncTools = (List<SyncToolSpecification>) context.getBean("syncTools");
			assertThat(syncTools).hasSize(1);
		});
	}

	@Test
	void multipleToolCallbacksConfiguration() {
		this.contextRunner.withUserConfiguration(TestMultipleToolsConfiguration.class).run(context -> {
			assertThat(context).hasSingleBean(ToolCallbackConverterAutoConfiguration.class);
			assertThat(context).hasBean("syncTools");

			@SuppressWarnings("unchecked")
			List<SyncToolSpecification> syncTools = (List<SyncToolSpecification>) context.getBean("syncTools");
			assertThat(syncTools).hasSize(2);
		});
	}

	@Test
	void toolResponseMimeTypeConfiguration() {
		this.contextRunner.withPropertyValues("spring.ai.mcp.server.tool-response-mime-type.test-tool=application/json")
			.withUserConfiguration(TestToolConfiguration.class)
			.run(context -> {
				assertThat(context).hasSingleBean(ToolCallbackConverterAutoConfiguration.class);
				assertThat(context).hasBean("syncTools");

				@SuppressWarnings("unchecked")
				List<SyncToolSpecification> syncTools = (List<SyncToolSpecification>) context.getBean("syncTools");
				assertThat(syncTools).hasSize(1);

				McpServerProperties properties = context.getBean(McpServerProperties.class);
				assertThat(properties.getToolResponseMimeType()).containsEntry("test-tool", "application/json");
			});
	}

	@Test
	void duplicateToolNamesDeduplication() {
		this.contextRunner.withUserConfiguration(TestDuplicateToolsConfiguration.class).run(context -> {
			assertThat(context).hasSingleBean(ToolCallbackConverterAutoConfiguration.class);
			assertThat(context).hasBean("syncTools");

			@SuppressWarnings("unchecked")
			List<SyncToolSpecification> syncTools = (List<SyncToolSpecification>) context.getBean("syncTools");

			// On duplicate key, keep the existing tool
			assertThat(syncTools).hasSize(1);
		});
	}

	@Test
	void syncToolsPreserveProviderOrder() {
		this.contextRunner.withUserConfiguration(TestOrderedToolCallbackProviderConfiguration.class).run(context -> {
			@SuppressWarnings("unchecked")
			List<SyncToolSpecification> syncTools = (List<SyncToolSpecification>) context.getBean("syncTools");
			assertThat(syncTools.stream().map(tool -> tool.tool().name()).toList())
				.containsExactlyElementsOf(expectedToolNames());
		});
	}

	@Test
	void asyncToolsPreserveProviderOrder() {
		this.contextRunner.withPropertyValues("spring.ai.mcp.server.type=ASYNC")
			.withUserConfiguration(TestOrderedToolCallbackProviderConfiguration.class)
			.run(context -> {
				@SuppressWarnings("unchecked")
				List<AsyncToolSpecification> asyncTools = (List<AsyncToolSpecification>) context.getBean("asyncTools");
				assertThat(asyncTools.stream().map(tool -> tool.tool().name()).toList())
					.containsExactlyElementsOf(expectedToolNames());
			});
	}

	@Test
	void conditionDisabledWhenServerDisabled() {
		this.contextRunner.withPropertyValues("spring.ai.mcp.server.enabled=false")
			.withUserConfiguration(TestToolConfiguration.class)
			.run(context -> {
				assertThat(context).doesNotHaveBean(ToolCallbackConverterAutoConfiguration.class);
				assertThat(context).doesNotHaveBean("syncTools");
				assertThat(context).doesNotHaveBean("asyncTools");
			});
	}

	@Test
	void conditionDisabledWhenToolCallbackConvertDisabled() {
		this.contextRunner.withPropertyValues("spring.ai.mcp.server.tool-callback-converter=false")
			.withUserConfiguration(TestToolConfiguration.class)
			.run(context -> {
				assertThat(context).doesNotHaveBean(ToolCallbackConverterAutoConfiguration.class);
				assertThat(context).doesNotHaveBean("syncTools");
				assertThat(context).doesNotHaveBean("asyncTools");
			});
	}

	@Test
	void conditionEnabledByDefault() {
		this.contextRunner.withUserConfiguration(TestToolConfiguration.class).run(context -> {
			assertThat(context).hasSingleBean(ToolCallbackConverterAutoConfiguration.class);
			assertThat(context).hasBean("syncTools");
		});
	}

	@Test
	void conditionEnabledExplicitly() {
		this.contextRunner
			.withPropertyValues("spring.ai.mcp.server.enabled=true",
					"spring.ai.mcp.server.tool-callback-converter=true")
			.withUserConfiguration(TestToolConfiguration.class)
			.run(context -> {
				assertThat(context).hasSingleBean(ToolCallbackConverterAutoConfiguration.class);
				assertThat(context).hasBean("syncTools");
			});
	}

	@Test
	void emptyToolCallbacksConfiguration() {
		this.contextRunner.run(context -> {
			assertThat(context).hasSingleBean(ToolCallbackConverterAutoConfiguration.class);
			assertThat(context).hasBean("syncTools");

			@SuppressWarnings("unchecked")
			List<SyncToolSpecification> syncTools = (List<SyncToolSpecification>) context.getBean("syncTools");
			assertThat(syncTools).isEmpty();
		});
	}

	@Test
	void mixedToolCallbacksAndProvidersConfiguration() {
		this.contextRunner
			.withUserConfiguration(TestToolConfiguration.class, TestMcpToolCallbackProviderConfiguration.class)
			.run(context -> {
				assertThat(context).hasSingleBean(ToolCallbackConverterAutoConfiguration.class);
				assertThat(context).hasBean("syncTools");

				@SuppressWarnings("unchecked")
				List<SyncToolSpecification> syncTools = (List<SyncToolSpecification>) context.getBean("syncTools");
				assertThat(syncTools).hasSize(2); // One from direct callback, one from
				// provider
			});
	}

	@Test
	void mcpClientToolsNotExposedByDefault() {
		new ApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(ToolCallbackConverterAutoConfiguration.class))
			.withPropertyValues("spring.ai.mcp.server.enabled=true")
			.withUserConfiguration(TestMcpToolCallbackProviderConfiguration.class, TestMcpToolConfiguration.class)
			.run(context -> {
				assertThat(context).hasSingleBean(ToolCallbackConverterAutoConfiguration.class);
				assertThat(context).hasBean("syncTools");

				@SuppressWarnings("unchecked")
				List<SyncToolSpecification> syncTools = (List<SyncToolSpecification>) context.getBean("syncTools");
				assertThat(syncTools).isEmpty();
			});
	}

	@Test
	void modernMcpClientToolsNotExposedByDefault() {
		new ApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(ToolCallbackConverterAutoConfiguration.class))
			.withPropertyValues("spring.ai.mcp.server.enabled=true")
			.withUserConfiguration(TestModernMcpToolConfiguration.class)
			.run(context -> {
				@SuppressWarnings("unchecked")
				List<SyncToolSpecification> syncTools = (List<SyncToolSpecification>) context.getBean("syncTools");
				assertThat(syncTools).isEmpty();
				// The provider creates a client each time it lists its tools.
				assertThat(context.getBean(TestModernMcpToolConfiguration.class).clientsCreated).hasValue(0);
			});
	}

	@Test
	void regularToolsExportedByDefault() {
		new ApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(ToolCallbackConverterAutoConfiguration.class))
			.withPropertyValues("spring.ai.mcp.server.enabled=true")
			.withUserConfiguration(TestRegularToolConfiguration.class)
			.run(context -> {
				assertThat(context).hasSingleBean(ToolCallbackConverterAutoConfiguration.class);
				assertThat(context).hasBean("syncTools");

				@SuppressWarnings("unchecked")
				List<SyncToolSpecification> syncTools = (List<SyncToolSpecification>) context.getBean("syncTools");
				assertThat(syncTools).hasSize(1);
			});
	}
	private static List<String> expectedToolNames() {
		return IntStream.rangeClosed(1, 30).mapToObj(i -> "tool_%02d".formatted(i)).toList();
	}
	
	@Configuration
	static class TestToolConfiguration {

		@Bean
		List<ToolCallback> testToolCallbacks() {
			McpSyncClient mockClient = Mockito.mock(McpSyncClient.class);
			McpSchema.Tool mockTool = Mockito.mock(McpSchema.Tool.class);
			McpSchema.CallToolResult mockResult = Mockito.mock(McpSchema.CallToolResult.class);

			Mockito.when(mockTool.name()).thenReturn("test-tool");
			Mockito.when(mockTool.description()).thenReturn("Test Tool");
			Mockito.when(mockClient.callTool(Mockito.any(McpSchema.CallToolRequest.class))).thenReturn(mockResult);
			when(mockClient.getClientInfo())
				.thenReturn(McpSchema.Implementation.builder("testClient", "1.0.0").build());

			return List.of(SyncMcpToolCallback.builder().mcpClient(mockClient).tool(mockTool).build());
		}

	}

	@Configuration
	static class TestRegularToolConfiguration {

		@Bean
		List<ToolCallback> testRegularToolCallbacks() {
			var regularToolCallback = FunctionToolCallback.builder("regular-tool", Function.identity())
				.description("Regular Tool")
				.inputType(String.class)
				.build();
			return List.of(regularToolCallback);
		}

	}

	@Configuration
	static class TestOrderedToolCallbackProviderConfiguration {

		@Bean
		ToolCallbackProvider orderedToolCallbackProvider() {
			return () -> IntStream.rangeClosed(1, 30)
				.mapToObj(i -> FunctionToolCallback.builder("tool_%02d".formatted(i), (String input) -> input)
					.description("Tool " + i)
					.inputType(String.class)
					.build())
				.toArray(ToolCallback[]::new);
		}

	}

	@Configuration
	static class TestMultipleToolsConfiguration {

		@Bean
		List<ToolCallback> testMultipleToolCallbacks() {
			McpSyncClient mockClient1 = Mockito.mock(McpSyncClient.class);
			McpSchema.Tool mockTool1 = Mockito.mock(McpSchema.Tool.class);
			McpSchema.CallToolResult mockResult1 = Mockito.mock(McpSchema.CallToolResult.class);

			Mockito.when(mockTool1.name()).thenReturn("test-tool-1");
			Mockito.when(mockTool1.description()).thenReturn("Test Tool 1");
			Mockito.when(mockClient1.callTool(Mockito.any(McpSchema.CallToolRequest.class))).thenReturn(mockResult1);
			when(mockClient1.getClientInfo())
				.thenReturn(McpSchema.Implementation.builder("testClient1", "1.0.0").build());

			McpSyncClient mockClient2 = Mockito.mock(McpSyncClient.class);
			McpSchema.Tool mockTool2 = Mockito.mock(McpSchema.Tool.class);
			McpSchema.CallToolResult mockResult2 = Mockito.mock(McpSchema.CallToolResult.class);

			Mockito.when(mockTool2.name()).thenReturn("test-tool-2");
			Mockito.when(mockTool2.description()).thenReturn("Test Tool 2");
			Mockito.when(mockClient2.callTool(Mockito.any(McpSchema.CallToolRequest.class))).thenReturn(mockResult2);
			when(mockClient2.getClientInfo())
				.thenReturn(McpSchema.Implementation.builder("testClient2", "1.0.0").build());

			return List.of(SyncMcpToolCallback.builder().mcpClient(mockClient1).tool(mockTool1).build(),
					SyncMcpToolCallback.builder().mcpClient(mockClient2).tool(mockTool2).build());
		}

	}

	@Configuration
	static class TestDuplicateToolsConfiguration {

		@Bean
		List<ToolCallback> testDuplicateToolCallbacks() {
			McpSyncClient mockClient1 = Mockito.mock(McpSyncClient.class);
			McpSchema.Tool mockTool1 = Mockito.mock(McpSchema.Tool.class);
			McpSchema.CallToolResult mockResult1 = Mockito.mock(McpSchema.CallToolResult.class);

			Mockito.when(mockTool1.name()).thenReturn("duplicate-tool");
			Mockito.when(mockTool1.description()).thenReturn("First Tool");
			Mockito.when(mockClient1.callTool(Mockito.any(McpSchema.CallToolRequest.class))).thenReturn(mockResult1);
			when(mockClient1.getClientInfo())
				.thenReturn(McpSchema.Implementation.builder("client", "1.0.0").title("server1").build());

			McpSyncClient mockClient2 = Mockito.mock(McpSyncClient.class);
			McpSchema.Tool mockTool2 = Mockito.mock(McpSchema.Tool.class);
			McpSchema.CallToolResult mockResult2 = Mockito.mock(McpSchema.CallToolResult.class);

			Mockito.when(mockTool2.name()).thenReturn("duplicate-tool");
			Mockito.when(mockTool2.description()).thenReturn("Second Tool");
			Mockito.when(mockClient2.callTool(Mockito.any(McpSchema.CallToolRequest.class))).thenReturn(mockResult2);
			when(mockClient2.getClientInfo())
				.thenReturn(McpSchema.Implementation.builder("client", "1.0.0").title("server2").build());

			return List.of(SyncMcpToolCallback.builder().mcpClient(mockClient1).tool(mockTool1).build(),
					SyncMcpToolCallback.builder().mcpClient(mockClient2).tool(mockTool2).build());
		}

	}

	@Configuration
	static class TestMcpToolConfiguration {

		@Bean
		List<ToolCallback> testToolCallbacks() {
			McpSyncClient mockClient = Mockito.mock(McpSyncClient.class);
			McpSchema.Tool mockTool = Mockito.mock(McpSchema.Tool.class);
			McpSchema.CallToolResult mockResult = Mockito.mock(McpSchema.CallToolResult.class);

			Mockito.when(mockTool.name()).thenReturn("test-tool");
			Mockito.when(mockTool.description()).thenReturn("Test Tool");
			Mockito.when(mockClient.callTool(Mockito.any(McpSchema.CallToolRequest.class))).thenReturn(mockResult);
			when(mockClient.getClientInfo())
				.thenReturn(McpSchema.Implementation.builder("testClient", "1.0.0").build());

			return List.of(SyncMcpToolCallback.builder().mcpClient(mockClient).tool(mockTool).build());
		}

	}

	@Configuration
	static class TestMcpToolCallbackProviderConfiguration {

		@Bean
		ToolCallbackProvider testMcpToolCallbackProvider() {
			McpSyncClient mockClient = Mockito.mock(McpSyncClient.class);
			McpSchema.Tool mockTool = Mockito.mock(McpSchema.Tool.class);
			McpSchema.CallToolResult mockResult = Mockito.mock(McpSchema.CallToolResult.class);

			Mockito.when(mockTool.name()).thenReturn("mcp-provider-tool");
			Mockito.when(mockTool.description()).thenReturn("MCP Provider Tool");
			Mockito.when(mockClient.callTool(Mockito.any(McpSchema.CallToolRequest.class))).thenReturn(mockResult);
			when(mockClient.getClientInfo())
				.thenReturn(McpSchema.Implementation.builder("testClient", "1.0.0").build());
			when(mockClient.getClientCapabilities()).thenReturn(McpSchema.ClientCapabilities.builder().build());

			McpSchema.ListToolsResult listToolsResult = McpSchema.ListToolsResult.builder(List.of(mockTool)).build();
			Mockito.when(mockClient.listTools()).thenReturn(listToolsResult);

			return org.springframework.ai.mcp.SyncMcpToolCallbackProvider.builder()
				.mcpClients(List.of(mockClient))
				.build();
		}

	}

	@Configuration(proxyBeanMethods = false)
	static class TestModernMcpToolConfiguration {

		final AtomicInteger clientsCreated = new AtomicInteger();

		@Bean
		List<ToolCallback> modernToolCallbacks() {
			io.modelcontextprotocol.modern.client.McpSyncClient client = io.modelcontextprotocol.modern.client.McpClient
				.sync(request -> Flux.empty())
				.build();
			io.modelcontextprotocol.modern.McpSchema.Tool tool = io.modelcontextprotocol.modern.McpSchema.Tool
				.builder("modern-tool", Map.of("type", "object"))
				.build();
			return List
				.of(SyncModernMcpToolCallback.builder().mcpClient(client).tool(tool).build(), AsyncModernMcpToolCallback
					.builder()
					.mcpClient(io.modelcontextprotocol.modern.client.McpClient.async(request -> Flux.empty()).build())
					.tool(tool)
					.prefixedToolName("async-modern-tool")
					.build());
		}

		@Bean
		ToolCallbackProvider asyncModernToolCallbackProvider() {
			McpModernConnectionInfo info = new McpModernConnectionInfo("billing",
					io.modelcontextprotocol.modern.McpSchema.Implementation.builder("test-client", "1").build());
			return AsyncModernMcpToolCallbackProvider.builder()
				.connection(AsyncModernMcpConnection.perRequest(info, () -> {
					this.clientsCreated.incrementAndGet();
					return io.modelcontextprotocol.modern.client.McpClient.async(request -> Flux.empty()).build();
				}))
				.build();
		}

		@Bean
		ToolCallbackProvider modernToolCallbackProvider() {
			McpModernConnectionInfo info = new McpModernConnectionInfo("tickets",
					io.modelcontextprotocol.modern.McpSchema.Implementation.builder("test-client", "1").build());
			return SyncModernMcpToolCallbackProvider.builder()
				.connection(SyncModernMcpConnection.perRequest(info, () -> {
					this.clientsCreated.incrementAndGet();
					return io.modelcontextprotocol.modern.client.McpClient.sync(request -> Flux.empty()).build();
				}))
				.build();
		}

	}

}
