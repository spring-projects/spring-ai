/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.client.common.autoconfigure;

import io.modelcontextprotocol.modern.client.transport.McpClientTransport;

/**
 * A transport to a modern MCP server, together with the name of its connection. The
 * modern counterpart of {@link NamedClientMcpTransport}.
 * <p>
 * Applications can contribute connections of their own by defining a bean of type
 * {@code List<NamedModernClientMcpTransport>}.
 *
 * @param name the name of the connection
 * @param transport the transport to the server
 * @author Christian Tzolov
 * @since 2.1.0
 */
public record NamedModernClientMcpTransport(String name, McpClientTransport transport) {

}
