/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.modern.client;

import java.util.Map;

import io.modelcontextprotocol.modern.McpSchema.Implementation;
import io.modelcontextprotocol.modern.McpSchema.Tool;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@link McpModernToolNamePrefixGenerator}.
 *
 * @author Christian Tzolov
 */
class McpModernToolNamePrefixGeneratorTests {

	private static final String LONG_TOOL_NAME = "search_the_tickets_of_all_projects_by_owner_and_state_and_label_and_date";

	private final McpModernToolNamePrefixGenerator generator = McpModernToolNamePrefixGenerator.connectionPrefix();

	@Test
	void toolIsNamedAfterItsConnection() {
		assertThat(this.generator.prefixedToolName(info("tickets"), tool("search"))).isEqualTo("tickets_search");
		// Characters that model providers reject are removed, hyphens become underscores.
		assertThat(this.generator.prefixedToolName(info("crm-eu"), tool("find.user"))).isEqualTo("crm_eu_finduser");
	}

	@Test
	void longNameKeepsTheConnectionAndStaysWithinTheLimit() {
		String name = this.generator.prefixedToolName(info("crm-eu"), tool(LONG_TOOL_NAME));

		assertThat(name).hasSize(McpModernToolNamePrefixGenerator.MAX_TOOL_NAME_LENGTH)
			.startsWith("crm_eu_search_the_tickets")
			.matches("[a-zA-Z0-9_]+");
		// The name depends on the connection and the tool only.
		assertThat(this.generator.prefixedToolName(info("crm-eu"), tool(LONG_TOOL_NAME))).isEqualTo(name);
	}

	@Test
	void longNamesOfDifferentConnectionsOrToolsDoNotBecomeTheSameName() {
		String ofEu = this.generator.prefixedToolName(info("crm-eu"), tool(LONG_TOOL_NAME));
		String ofUs = this.generator.prefixedToolName(info("crm-us"), tool(LONG_TOOL_NAME));
		// Two tools of one connection whose names only differ after the limit.
		String ofEuToo = this.generator.prefixedToolName(info("crm-eu"), tool(LONG_TOOL_NAME + "_sorted"));

		assertThat(ofEu).isNotEqualTo(ofUs).isNotEqualTo(ofEuToo);
		assertThat(ofUs).startsWith("crm_us_");
	}

	private static McpModernConnectionInfo info(String name) {
		return new McpModernConnectionInfo(name, Implementation.builder("test-client", "1").build());
	}

	private static Tool tool(String name) {
		return Tool.builder(name, Map.of("type", "object")).build();
	}

}
