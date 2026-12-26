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
 * @deprecated in favor of {@code McpServerCustomizer<McpServer.SyncSpecification<?>>},
 * see {@link McpServerCustomizer}
 */
@Deprecated(since = "2.1.0", forRemoval = true)
public interface McpSyncServerCustomizer extends McpServerCustomizer<McpServer.SyncSpecification<?>> {

	@Override
	void customize(McpServer.SyncSpecification<?> serverBuilder);

}
