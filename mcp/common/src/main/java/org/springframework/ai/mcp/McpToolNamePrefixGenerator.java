/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp;

import io.modelcontextprotocol.spec.McpSchema.Tool;

/**
 * Strategy interface for generating prefixed tool name based on MCP client/server and
 * Tool information.
 *
 * <p>
 * Implementations of this interface can define custom logic to create meaningful and
 * unique prefixes for tools, useful for avoiding name collisions in environments where
 * multiple MCP Servers provide tools.
 * </p>
 *
 * <p>
 * The prefix generation can take into account various aspects of the MCP client, server
 * and tool, such as client capabilities, client information, and server initialization
 * results, as well as specific attributes of the tool itself.
 * </p>
 *
 * @author Christian Tzolov
 */
public interface McpToolNamePrefixGenerator {

	String prefixedToolName(McpConnectionInfo mcpConnectionInfo, Tool tool);

	/**
	 * Static factory method to create a no-op prefix generator that returns the tool name
	 * @return a prefix generator that returns the tool name as-is
	 */
	static McpToolNamePrefixGenerator noPrefix() {
		return (mcpConnectionInfo, tool) -> tool.name();
	}

}
