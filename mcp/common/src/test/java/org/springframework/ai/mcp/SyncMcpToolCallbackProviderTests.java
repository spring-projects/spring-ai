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

package org.springframework.ai.mcp;

import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.ClientCapabilities;
import io.modelcontextprotocol.spec.McpSchema.Implementation;
import io.modelcontextprotocol.spec.McpSchema.ListToolsResult;
import io.modelcontextprotocol.spec.McpSchema.Tool;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.DefaultToolCallingManager;
import org.springframework.ai.model.tool.ToolCallConfirmationPolicy;
import org.springframework.ai.model.tool.ToolCallConfirmationRequiredException;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.definition.DefaultToolDefinition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SyncMcpToolCallbackProviderTests {

	@Mock
	private McpSyncClient mcpClient;

	@Test
	void getToolCallbacksShouldReturnEmptyArrayWhenNoTools() {
		ListToolsResult listToolsResult = mock(ListToolsResult.class);
		when(listToolsResult.tools()).thenReturn(List.of());
		when(this.mcpClient.listTools()).thenReturn(listToolsResult);

		SyncMcpToolCallbackProvider provider = SyncMcpToolCallbackProvider.builder().mcpClients(this.mcpClient).build();

		var callbacks = provider.getToolCallbacks();

		assertThat(callbacks).isEmpty();
	}

	@Test
	void getToolCallbacksShouldReturnEmptyArrayWhenNoClients() {
		SyncMcpToolCallbackProvider provider = SyncMcpToolCallbackProvider.builder().build();

		var callbacks = provider.getToolCallbacks();

		assertThat(callbacks).isEmpty();
	}

	@Test
	void getToolCallbacksShouldReturnCallbacksForEachTool() {
		var clientInfo = Implementation.builder("testClient", "1.0.0").build();
		when(this.mcpClient.getClientInfo()).thenReturn(clientInfo);
		var clientCapabilities = new ClientCapabilities(null, null, null, null);
		when(this.mcpClient.getClientCapabilities()).thenReturn(clientCapabilities);

		Tool tool1 = mock(Tool.class);
		when(tool1.name()).thenReturn("tool1");

		Tool tool2 = mock(Tool.class);
		when(tool2.name()).thenReturn("tool2");

		ListToolsResult listToolsResult = mock(ListToolsResult.class);
		when(listToolsResult.tools()).thenReturn(List.of(tool1, tool2));
		when(this.mcpClient.listTools()).thenReturn(listToolsResult);

		SyncMcpToolCallbackProvider provider = SyncMcpToolCallbackProvider.builder().mcpClients(this.mcpClient).build();

		var callbacks = provider.getToolCallbacks();

		assertThat(callbacks).hasSize(2);
	}

	@Test
	void getToolCallbacksShouldThrowExceptionForDuplicateToolNames() {
		var clientInfo = Implementation.builder("testClient", "1.0.0").build();
		when(this.mcpClient.getClientInfo()).thenReturn(clientInfo);
		var clientCapabilities = new ClientCapabilities(null, null, null, null);
		when(this.mcpClient.getClientCapabilities()).thenReturn(clientCapabilities);

		Tool tool1 = mock(Tool.class);
		when(tool1.name()).thenReturn("sameName");

		Tool tool2 = mock(Tool.class);
		when(tool2.name()).thenReturn("sameName");

		ListToolsResult listToolsResult = mock(ListToolsResult.class);
		when(listToolsResult.tools()).thenReturn(List.of(tool1, tool2));
		when(this.mcpClient.listTools()).thenReturn(listToolsResult);

		SyncMcpToolCallbackProvider provider = SyncMcpToolCallbackProvider.builder().mcpClients(this.mcpClient).build();

		var toolCallbacks = provider.getToolCallbacks();
		assertThat(toolCallbacks).hasSize(2);
		assertThat(toolCallbacks[0].getToolDefinition().name()).isEqualTo("sameName");
		assertThat(toolCallbacks[1].getToolDefinition().name()).isEqualTo("alt_1_sameName");

		SyncMcpToolCallbackProvider provider2 = SyncMcpToolCallbackProvider.builder()
			.toolNamePrefixGenerator(McpToolNamePrefixGenerator.noPrefix())
			.mcpClients(this.mcpClient)
			.build();

		assertThatThrownBy(() -> provider2.getToolCallbacks()).isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("Multiple tools with the same name");
	}

	@Test
	void confirmationByNameDoesNotCoverRenamedDuplicateTool() {
		McpSyncClient first = clientWithTool("first", "deleteFile");
		McpSyncClient second = clientWithTool("second", "deleteFile");
		when(second.callTool(any()))
			.thenReturn(CallToolResult.builder().addTextContent("deleted").isError(false).build());
		ToolCallback[] callbacks = SyncMcpToolCallbackProvider.builder()
			.mcpClients(first, second)
			.build()
			.getToolCallbacks();

		ToolCallingManager byName = DefaultToolCallingManager.builder()
			.toolCallConfirmationPolicy(ToolCallConfirmationPolicy.forTools("deleteFile"))
			.build();

		assertThatThrownBy(() -> executeToolCall(byName, callbacks, "deleteFile"))
			.isInstanceOf(ToolCallConfirmationRequiredException.class);
		verify(first, never()).callTool(any());

		// The second server's tool runs without confirmation
		executeToolCall(byName, callbacks, "alt_1_deleteFile");
		verify(second).callTool(any());
	}

	@Test
	void confirmationForAllButNamedToolsCoversRenamedDuplicateTool() {
		McpSyncClient first = clientWithTool("first", "deleteFile");
		McpSyncClient second = clientWithTool("second", "deleteFile");
		ToolCallback[] callbacks = SyncMcpToolCallbackProvider.builder()
			.mcpClients(first, second)
			.build()
			.getToolCallbacks();

		Set<String> exempt = Set.of("getWeather");
		ToolCallingManager allExcept = DefaultToolCallingManager.builder()
			.toolCallConfirmationPolicy((toolCall, toolMetadata) -> !exempt.contains(toolCall.name()))
			.build();

		for (String toolName : List.of("deleteFile", "alt_1_deleteFile")) {
			assertThatThrownBy(() -> executeToolCall(allExcept, callbacks, toolName))
				.isInstanceOf(ToolCallConfirmationRequiredException.class);
		}
		verify(first, never()).callTool(any());
		verify(second, never()).callTool(any());
	}

	private static McpSyncClient clientWithTool(String clientName, String toolName) {
		Tool tool = mock(Tool.class);
		when(tool.name()).thenReturn(toolName);
		ListToolsResult listToolsResult = mock(ListToolsResult.class);
		when(listToolsResult.tools()).thenReturn(List.of(tool));
		McpSyncClient client = mock(McpSyncClient.class);
		when(client.getClientInfo()).thenReturn(Implementation.builder(clientName, "1.0.0").build());
		when(client.getClientCapabilities()).thenReturn(new ClientCapabilities(null, null, null, null));
		when(client.listTools()).thenReturn(listToolsResult);
		return client;
	}

	private static void executeToolCall(ToolCallingManager manager, ToolCallback[] callbacks, String toolName) {
		AssistantMessage reply = AssistantMessage.builder()
			.content("")
			.toolCalls(List.of(new AssistantMessage.ToolCall("call_1", "function", toolName, "{}")))
			.build();
		Prompt prompt = new Prompt(List.of(new UserMessage("Clean up")),
				ToolCallingChatOptions.builder().toolCallbacks(callbacks).build());
		manager.executeToolCalls(prompt, new ChatResponse(List.of(new Generation(reply))));
	}

	@Test
	void getSameNameToolsButDifferentClientInfoNamesShouldProduceDifferentToolCallbackNames() {
		Tool tool1 = mock(Tool.class);
		when(tool1.name()).thenReturn("sameName");

		Tool tool2 = mock(Tool.class);
		when(tool2.name()).thenReturn("sameName");

		McpSyncClient mcpClient1 = mock(McpSyncClient.class);
		ListToolsResult listToolsResult1 = mock(ListToolsResult.class);
		when(listToolsResult1.tools()).thenReturn(List.of(tool1));
		when(mcpClient1.listTools()).thenReturn(listToolsResult1);

		var clientInfo1 = Implementation.builder("FirstClient", "1.0.0").build();
		when(mcpClient1.getClientInfo()).thenReturn(clientInfo1);
		var clientCapabilities1 = new ClientCapabilities(null, null, null, null);
		when(mcpClient1.getClientCapabilities()).thenReturn(clientCapabilities1);

		McpSyncClient mcpClient2 = mock(McpSyncClient.class);
		ListToolsResult listToolsResult2 = mock(ListToolsResult.class);
		when(listToolsResult2.tools()).thenReturn(List.of(tool2));
		when(mcpClient2.listTools()).thenReturn(listToolsResult2);

		var clientInfo2 = Implementation.builder("SecondClient", "1.0.0").build();
		when(mcpClient2.getClientInfo()).thenReturn(clientInfo2);
		var clientCapabilities2 = new ClientCapabilities(null, null, null, null);
		when(mcpClient2.getClientCapabilities()).thenReturn(clientCapabilities2);

		SyncMcpToolCallbackProvider provider = SyncMcpToolCallbackProvider.builder()
			.mcpClients(mcpClient1, mcpClient2)
			.build();

		var callbacks = provider.getToolCallbacks();

		assertThat(callbacks).hasSize(2);
	}

	@Test
	void toolFilterShouldAcceptAllToolsByDefault() {
		var clientInfo = Implementation.builder("testClient", "1.0.0").build();
		when(this.mcpClient.getClientInfo()).thenReturn(clientInfo);
		var clientCapabilities = new ClientCapabilities(null, null, null, null);
		when(this.mcpClient.getClientCapabilities()).thenReturn(clientCapabilities);

		Tool tool1 = mock(Tool.class);
		when(tool1.name()).thenReturn("tool1");

		Tool tool2 = mock(Tool.class);
		when(tool2.name()).thenReturn("tool2");

		ListToolsResult listToolsResult = mock(ListToolsResult.class);
		when(listToolsResult.tools()).thenReturn(List.of(tool1, tool2));
		when(this.mcpClient.listTools()).thenReturn(listToolsResult);

		// Using the builder without explicit filter (should use default filter that
		// accepts all)
		SyncMcpToolCallbackProvider provider = SyncMcpToolCallbackProvider.builder().mcpClients(this.mcpClient).build();

		var callbacks = provider.getToolCallbacks();

		assertThat(callbacks).hasSize(2);
	}

	@Test
	void toolFilterShouldRejectAllToolsWhenConfigured() {
		Tool tool1 = mock(Tool.class);
		Tool tool2 = mock(Tool.class);

		ListToolsResult listToolsResult = mock(ListToolsResult.class);
		when(listToolsResult.tools()).thenReturn(List.of(tool1, tool2));
		when(this.mcpClient.listTools()).thenReturn(listToolsResult);

		var clientInfo = Implementation.builder("testClient", "1.0.0").build();
		when(this.mcpClient.getClientInfo()).thenReturn(clientInfo);
		var clientCapabilities = new ClientCapabilities(null, null, null, null);
		when(this.mcpClient.getClientCapabilities()).thenReturn(clientCapabilities);

		// Create a filter that rejects all tools
		McpToolFilter rejectAllFilter = (client, tool) -> false;

		SyncMcpToolCallbackProvider provider = SyncMcpToolCallbackProvider.builder()
			.toolFilter(rejectAllFilter)
			.toolNamePrefixGenerator(new DefaultMcpToolNamePrefixGenerator())
			.mcpClients(this.mcpClient)
			.build();

		var callbacks = provider.getToolCallbacks();

		assertThat(callbacks).isEmpty();
	}

	@Test
	void toolFilterShouldFilterToolsByNameWhenConfigured() {
		var clientInfo = Implementation.builder("testClient", "1.0.0").build();
		when(this.mcpClient.getClientInfo()).thenReturn(clientInfo);
		var clientCapabilities = new ClientCapabilities(null, null, null, null);
		when(this.mcpClient.getClientCapabilities()).thenReturn(clientCapabilities);

		Tool tool1 = mock(Tool.class);
		when(tool1.name()).thenReturn("tool1");

		Tool tool2 = mock(Tool.class);
		when(tool2.name()).thenReturn("tool2");

		Tool tool3 = mock(Tool.class);
		when(tool3.name()).thenReturn("tool3");

		ListToolsResult listToolsResult = mock(ListToolsResult.class);
		when(listToolsResult.tools()).thenReturn(List.of(tool1, tool2, tool3));
		when(this.mcpClient.listTools()).thenReturn(listToolsResult);

		// Create a filter that only accepts tools with names containing "2" or "3"
		McpToolFilter nameFilter = (client, tool) -> tool.name().contains("2") || tool.name().contains("3");

		SyncMcpToolCallbackProvider provider = SyncMcpToolCallbackProvider.builder()
			.toolFilter(nameFilter)
			.toolNamePrefixGenerator(new DefaultMcpToolNamePrefixGenerator())
			.mcpClients(this.mcpClient)
			.build();

		var callbacks = provider.getToolCallbacks();

		assertThat(callbacks).hasSize(2);
		assertThat(callbacks[0].getToolDefinition().name()).isEqualTo("tool2");
		assertThat(callbacks[1].getToolDefinition().name()).isEqualTo("tool3");
	}

	@Test
	void toolFilterShouldFilterToolsByClientWhenConfigured() {
		Tool tool1 = mock(Tool.class);
		when(tool1.name()).thenReturn("tool1");

		Tool tool2 = mock(Tool.class);

		McpSyncClient mcpClient1 = mock(McpSyncClient.class);
		ListToolsResult listToolsResult1 = mock(ListToolsResult.class);
		when(listToolsResult1.tools()).thenReturn(List.of(tool1));
		when(mcpClient1.listTools()).thenReturn(listToolsResult1);

		var clientInfo1 = Implementation.builder("testClient1", "1.0.0").build();
		when(mcpClient1.getClientInfo()).thenReturn(clientInfo1);
		var clientCapabilities1 = new ClientCapabilities(null, null, null, null);
		when(mcpClient1.getClientCapabilities()).thenReturn(clientCapabilities1);

		McpSyncClient mcpClient2 = mock(McpSyncClient.class);
		ListToolsResult listToolsResult2 = mock(ListToolsResult.class);
		when(listToolsResult2.tools()).thenReturn(List.of(tool2));
		when(mcpClient2.listTools()).thenReturn(listToolsResult2);

		var clientInfo2 = Implementation.builder("testClient2", "1.0.0").build();
		when(mcpClient2.getClientInfo()).thenReturn(clientInfo2);
		var clientCapabilities2 = new ClientCapabilities(null, null, null, null);
		when(mcpClient2.getClientCapabilities()).thenReturn(clientCapabilities2);

		// Create a filter that only accepts tools from client1
		McpToolFilter clientFilter = (mcpConnectionInfo,
				tool) -> mcpConnectionInfo.clientInfo().name().equals("testClient1");

		SyncMcpToolCallbackProvider provider = SyncMcpToolCallbackProvider.builder()
			.toolFilter(clientFilter)
			.toolNamePrefixGenerator(new DefaultMcpToolNamePrefixGenerator())
			.mcpClients(mcpClient1, mcpClient2)
			.build();

		var callbacks = provider.getToolCallbacks();

		assertThat(callbacks).hasSize(1);
		assertThat(callbacks[0].getToolDefinition().name()).isEqualTo("tool1");
	}

	@Test
	void toolFilterShouldCombineClientAndToolCriteriaWhenConfigured() {
		Tool tool1 = mock(Tool.class);
		when(tool1.name()).thenReturn("weather");

		Tool tool2 = mock(Tool.class);
		when(tool2.name()).thenReturn("calculator");

		McpSyncClient weatherClient = mock(McpSyncClient.class);
		ListToolsResult weatherResult = mock(ListToolsResult.class);
		when(weatherResult.tools()).thenReturn(List.of(tool1, tool2));
		when(weatherClient.listTools()).thenReturn(weatherResult);

		var weatherClientInfo = Implementation.builder("weather-service", "1.0.0").build();
		when(weatherClient.getClientInfo()).thenReturn(weatherClientInfo);
		var weatherCapabilities = new ClientCapabilities(null, null, null, null);
		when(weatherClient.getClientCapabilities()).thenReturn(weatherCapabilities);

		// Create a filter that only accepts weather tools from the weather service
		McpToolFilter complexFilter = (mcpConnectionInfo,
				tool) -> mcpConnectionInfo.clientInfo().name().equals("weather-service")
						&& tool.name().equals("weather");

		SyncMcpToolCallbackProvider provider = SyncMcpToolCallbackProvider.builder()
			.toolFilter(complexFilter)
			.toolNamePrefixGenerator(new DefaultMcpToolNamePrefixGenerator())
			.mcpClients(weatherClient)
			.build();

		var callbacks = provider.getToolCallbacks();

		assertThat(callbacks).hasSize(1);
		assertThat(callbacks[0].getToolDefinition().name()).isEqualTo("weather");
	}

	@Test
	void builderShouldSupportAddMcpClient() {
		var clientInfo1 = Implementation.builder("testClient1", "1.0.0").build();
		var clientCapabilities1 = new ClientCapabilities(null, null, null, null);
		var clientInfo2 = Implementation.builder("testClient2", "1.0.0").build();
		var clientCapabilities2 = new ClientCapabilities(null, null, null, null);

		Tool tool1 = mock(Tool.class);
		when(tool1.name()).thenReturn("tool1");

		Tool tool2 = mock(Tool.class);
		when(tool2.name()).thenReturn("tool2");

		McpSyncClient mcpClient1 = mock(McpSyncClient.class);
		ListToolsResult listToolsResult1 = mock(ListToolsResult.class);
		when(listToolsResult1.tools()).thenReturn(List.of(tool1));
		when(mcpClient1.listTools()).thenReturn(listToolsResult1);
		when(mcpClient1.getClientInfo()).thenReturn(clientInfo1);
		when(mcpClient1.getClientCapabilities()).thenReturn(clientCapabilities1);

		McpSyncClient mcpClient2 = mock(McpSyncClient.class);
		ListToolsResult listToolsResult2 = mock(ListToolsResult.class);
		when(listToolsResult2.tools()).thenReturn(List.of(tool2));
		when(mcpClient2.listTools()).thenReturn(listToolsResult2);
		when(mcpClient2.getClientInfo()).thenReturn(clientInfo2);
		when(mcpClient2.getClientCapabilities()).thenReturn(clientCapabilities2);

		SyncMcpToolCallbackProvider provider = SyncMcpToolCallbackProvider.builder()
			.addMcpClient(mcpClient1)
			.addMcpClient(mcpClient2)
			.build();

		var callbacks = provider.getToolCallbacks();

		assertThat(callbacks).hasSize(2);
	}

	@Test
	void syncToolCallbacksStaticMethodShouldReturnEmptyListWhenNoClients() {
		var callbacks = SyncMcpToolCallbackProvider.syncToolCallbacks(List.of());

		assertThat(callbacks).isEmpty();
	}

	@Test
	void syncToolCallbacksStaticMethodShouldReturnEmptyListWhenNullClients() {
		var callbacks = SyncMcpToolCallbackProvider.syncToolCallbacks(null);

		assertThat(callbacks).isEmpty();
	}

	@Test
	void syncToolCallbacksStaticMethodShouldReturnCallbacks() {
		var clientInfo = Implementation.builder("testClient", "1.0.0").build();
		when(this.mcpClient.getClientInfo()).thenReturn(clientInfo);
		var clientCapabilities = new ClientCapabilities(null, null, null, null);
		when(this.mcpClient.getClientCapabilities()).thenReturn(clientCapabilities);

		Tool tool1 = mock(Tool.class);
		when(tool1.name()).thenReturn("tool1");

		ListToolsResult listToolsResult = mock(ListToolsResult.class);
		when(listToolsResult.tools()).thenReturn(List.of(tool1));
		when(this.mcpClient.listTools()).thenReturn(listToolsResult);

		var callbacks = SyncMcpToolCallbackProvider.syncToolCallbacks(List.of(this.mcpClient));

		assertThat(callbacks).hasSize(1);
	}

	@Test
	void builderShouldSupportToolContextToMcpMetaConverter() {
		var clientInfo = Implementation.builder("testClient", "1.0.0").build();
		when(this.mcpClient.getClientInfo()).thenReturn(clientInfo);
		var clientCapabilities = new ClientCapabilities(null, null, null, null);
		when(this.mcpClient.getClientCapabilities()).thenReturn(clientCapabilities);

		Tool tool1 = mock(Tool.class);
		when(tool1.name()).thenReturn("tool1");

		ListToolsResult listToolsResult = mock(ListToolsResult.class);
		when(listToolsResult.tools()).thenReturn(List.of(tool1));
		when(this.mcpClient.listTools()).thenReturn(listToolsResult);

		ToolContextToMcpMetaConverter customConverter = ToolContextToMcpMetaConverter.defaultConverter();

		SyncMcpToolCallbackProvider provider = SyncMcpToolCallbackProvider.builder()
			.mcpClients(this.mcpClient)
			.toolContextToMcpMetaConverter(customConverter)
			.build();

		var callbacks = provider.getToolCallbacks();

		assertThat(callbacks).hasSize(1);
	}

	@Test
	void builderShouldSupportMcpClientsAsList() {
		var clientInfo = Implementation.builder("testClient", "1.0.0").build();
		when(this.mcpClient.getClientInfo()).thenReturn(clientInfo);
		var clientCapabilities = new ClientCapabilities(null, null, null, null);
		when(this.mcpClient.getClientCapabilities()).thenReturn(clientCapabilities);

		Tool tool1 = mock(Tool.class);
		when(tool1.name()).thenReturn("tool1");

		ListToolsResult listToolsResult = mock(ListToolsResult.class);
		when(listToolsResult.tools()).thenReturn(List.of(tool1));
		when(this.mcpClient.listTools()).thenReturn(listToolsResult);

		SyncMcpToolCallbackProvider provider = SyncMcpToolCallbackProvider.builder()
			.mcpClients(List.of(this.mcpClient))
			.build();

		var callbacks = provider.getToolCallbacks();

		assertThat(callbacks).hasSize(1);
	}

	@Test
	void modernToolCallbacksAreReturnedWithTheLegacyOnesAndResolvedOnEveryCall() {
		stubLegacyClientWithTool("tool1");
		AtomicInteger modernResolutions = new AtomicInteger();
		ToolCallbackProvider modernProvider = () -> {
			modernResolutions.incrementAndGet();
			return new ToolCallback[] { toolCallbackNamed("tickets_search") };
		};

		SyncMcpToolCallbackProvider provider = SyncMcpToolCallbackProvider.builder()
			.mcpClients(this.mcpClient)
			.modernToolCallbackProvider(modernProvider)
			.build();

		provider.getToolCallbacks();
		ToolCallback[] callbacks = provider.getToolCallbacks();

		assertThat(callbacks).extracting(callback -> callback.getToolDefinition().name())
			.containsExactly("tool1", "tickets_search");
		// The legacy tools are listed once and cached; the modern ones are not cached.
		verify(this.mcpClient, times(1)).listTools();
		assertThat(modernResolutions).hasValue(2);
	}

	@Test
	void sameToolNameOnALegacyAndAModernConnectionIsRejected() {
		stubLegacyClientWithTool("search");

		SyncMcpToolCallbackProvider provider = SyncMcpToolCallbackProvider.builder()
			.mcpClients(this.mcpClient)
			.modernToolCallbackProvider(() -> new ToolCallback[] { toolCallbackNamed("search") })
			.build();

		assertThatThrownBy(provider::getToolCallbacks).isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("search");
	}

	private void stubLegacyClientWithTool(String toolName) {
		when(this.mcpClient.getClientInfo()).thenReturn(Implementation.builder("testClient", "1.0.0").build());
		when(this.mcpClient.getClientCapabilities()).thenReturn(new ClientCapabilities(null, null, null, null));
		Tool tool = mock(Tool.class);
		when(tool.name()).thenReturn(toolName);
		ListToolsResult listToolsResult = mock(ListToolsResult.class);
		when(listToolsResult.tools()).thenReturn(List.of(tool));
		when(this.mcpClient.listTools()).thenReturn(listToolsResult);
	}

	private static ToolCallback toolCallbackNamed(String name) {
		ToolCallback toolCallback = mock(ToolCallback.class);
		when(toolCallback.getToolDefinition())
			.thenReturn(DefaultToolDefinition.builder().name(name).description(name).inputSchema("{}").build());
		return toolCallback;
	}

}
