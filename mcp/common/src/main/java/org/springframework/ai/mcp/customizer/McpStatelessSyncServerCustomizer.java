/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.customizer;

import io.modelcontextprotocol.server.McpServer;

/**
 * Interface for customizing stateless synchronous MCP server configurations.
 *
 * @author Niklas Herder
 * @since 2.0.2
 * @see io.modelcontextprotocol.server.McpServer.StatelessSyncSpecification
 */
public interface McpStatelessSyncServerCustomizer {

	void customize(McpServer.StatelessSyncSpecification serverBuilder);

}
