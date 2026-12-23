/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.modern.client;

import io.modelcontextprotocol.modern.McpSchema.Implementation;

import org.springframework.util.Assert;

/**
 * Describes a connection to a modern MCP server, for {@link McpModernToolFilter} and
 * {@link McpModernToolNamePrefixGenerator}.
 * <p>
 * The modern protocol has no initialization handshake, so the server's info and
 * capabilities are not part of this record. Use the client's {@code discover()} method
 * when they are needed.
 *
 * @param name the name of the connection, as configured by the application
 * @param clientInfo the name and version the client sends to the server
 * @author Christian Tzolov
 * @since 2.1.0
 */
public record McpModernConnectionInfo(String name, Implementation clientInfo) {

	public McpModernConnectionInfo {
		Assert.hasText(name, "name must not be empty");
		Assert.notNull(clientInfo, "clientInfo must not be null");
	}

}
