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
 * @see McpServer.AsyncSpecification
 * @deprecated in favor of {@code McpServerCustomizer<McpServer.AsyncSpecification<?>>},
 * see {@link McpServerCustomizer}
 */
@Deprecated(since = "2.1.0", forRemoval = true)
public interface McpAsyncServerCustomizer extends McpServerCustomizer<McpServer.AsyncSpecification<?>> {

	@Override
	void customize(McpServer.AsyncSpecification<?> serverBuilder);

}
