/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp;

import java.util.Map;

import io.modelcontextprotocol.spec.McpSchema.ClientCapabilities;
import io.modelcontextprotocol.spec.McpSchema.Implementation;
import io.modelcontextprotocol.spec.McpSchema.Tool;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@link DefaultMcpToolNamePrefixGenerator}.
 */
class DefaultMcpToolNamePrefixGeneratorTests {

	@Test
	void prefixedToolNameShouldKeepResolvedNamesStableAcrossCalls() {
		DefaultMcpToolNamePrefixGenerator generator = new DefaultMcpToolNamePrefixGenerator();
		McpConnectionInfo serverA = connection("server-a");
		McpConnectionInfo serverB = connection("server-b");

		String firstA = generator.prefixedToolName(serverA, tool("search"));
		String firstB = generator.prefixedToolName(serverB, tool("search"));

		assertThat(firstA).isEqualTo("search");
		assertThat(firstB).isEqualTo("alt_1_search");

		// A tools/list refresh yields equal tool definitions again
		String secondA = generator.prefixedToolName(serverA, tool("search"));
		String secondB = generator.prefixedToolName(serverB, tool("search"));

		assertThat(secondA).isEqualTo(firstA);
		assertThat(secondB).isEqualTo(firstB);
	}

	@Test
	void prefixedToolNameShouldStayStableWhenToolDefinitionChanges() {
		DefaultMcpToolNamePrefixGenerator generator = new DefaultMcpToolNamePrefixGenerator();
		McpConnectionInfo serverA = connection("server-a");

		Tool initial = tool("search", "search the corpus",
				Map.of("type", "object", "properties", Map.of("query", Map.of("type", "string"))));
		Tool updatedDescription = tool("search", "search the corpus with filters",
				Map.of("type", "object", "properties", Map.of("query", Map.of("type", "string"))));
		Tool updatedSchema = tool("search", "search the corpus with filters", Map.of("type", "object", "properties",
				Map.of("query", Map.of("type", "string"), "limit", Map.of("type", "integer"))));

		assertThat(generator.prefixedToolName(serverA, initial)).isEqualTo("search");
		assertThat(generator.prefixedToolName(serverA, updatedDescription)).isEqualTo("search");
		assertThat(generator.prefixedToolName(serverA, updatedSchema)).isEqualTo("search");
	}

	@Test
	void prefixedToolNameShouldKeepCollisionNamesStableWhenToolDefinitionsChange() {
		DefaultMcpToolNamePrefixGenerator generator = new DefaultMcpToolNamePrefixGenerator();
		McpConnectionInfo serverA = connection("server-a");
		McpConnectionInfo serverB = connection("server-b");

		Tool initialA = tool("search", "search server A",
				Map.of("type", "object", "properties", Map.of("query", Map.of("type", "string"))));
		Tool initialB = tool("search", "search server B",
				Map.of("type", "object", "properties", Map.of("query", Map.of("type", "string"))));

		assertThat(generator.prefixedToolName(serverA, initialA)).isEqualTo("search");
		assertThat(generator.prefixedToolName(serverB, initialB)).isEqualTo("alt_1_search");

		Tool updatedA = tool("search", "search server A v2", Map.of("type", "object", "properties",
				Map.of("query", Map.of("type", "string"), "page", Map.of("type", "integer"))));
		Tool updatedB = tool("search", "search server B v2", Map.of("type", "object", "properties",
				Map.of("query", Map.of("type", "string"), "limit", Map.of("type", "integer"))));

		assertThat(generator.prefixedToolName(serverA, updatedA)).isEqualTo("search");
		assertThat(generator.prefixedToolName(serverB, updatedB)).isEqualTo("alt_1_search");
	}

	private static McpConnectionInfo connection(String clientName) {
		return McpConnectionInfo.builder()
			.clientCapabilities(new ClientCapabilities(null, null, null, null))
			.clientInfo(Implementation.builder(clientName, "1.0.0").build())
			.build();
	}

	private static Tool tool(String name) {
		return tool(name, "search the corpus", Map.of("type", "object"));
	}

	private static Tool tool(String name, String description, Map<String, Object> inputSchema) {
		return Tool.builder(name, inputSchema).description(description).build();
	}

}
