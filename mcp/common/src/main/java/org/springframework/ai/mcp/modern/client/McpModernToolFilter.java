/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.modern.client;

import java.util.function.BiPredicate;

import io.modelcontextprotocol.modern.McpSchema.Tool;

/**
 * Decides which tools of a modern MCP server {@link SyncModernMcpToolCallbackProvider}
 * and {@link AsyncModernMcpToolCallbackProvider} expose. A tool is exposed when the
 * predicate returns {@code true} for the connection and the tool.
 *
 * @author Christian Tzolov
 * @since 2.1.0
 */
@FunctionalInterface
public interface McpModernToolFilter extends BiPredicate<McpModernConnectionInfo, Tool> {

	/**
	 * A filter that exposes every tool.
	 * @return the filter
	 */
	static McpModernToolFilter acceptAll() {
		return (connectionInfo, tool) -> true;
	}

}
