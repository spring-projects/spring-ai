/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.customizer;

import io.modelcontextprotocol.server.McpServer;

/**
 * Interface for customizing synchronous MCP server configurations.
 *
 * @author Daniel Garnier-Moiroux
 * @since 1.1.3
 * @see io.modelcontextprotocol.server.McpServer.SyncSpecification
 */
public interface McpSyncServerCustomizer {

	void customize(McpServer.SyncSpecification<?> serverBuilder);

}
