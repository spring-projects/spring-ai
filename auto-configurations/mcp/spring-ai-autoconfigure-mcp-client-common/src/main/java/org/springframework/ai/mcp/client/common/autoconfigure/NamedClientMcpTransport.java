/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.client.common.autoconfigure;

import io.modelcontextprotocol.spec.McpClientTransport;

/**
 * A named MCP client transport. Usually created by the transport auto-configurations, but
 * you can also create them manually.
 *
 * @param name the name of the transport. Usually the name of the server connection.
 * @param transport the MCP client transport.
 * @author Christian Tzolov
 * @since 1.0.0
 */
public record NamedClientMcpTransport(String name, McpClientTransport transport) {

}
