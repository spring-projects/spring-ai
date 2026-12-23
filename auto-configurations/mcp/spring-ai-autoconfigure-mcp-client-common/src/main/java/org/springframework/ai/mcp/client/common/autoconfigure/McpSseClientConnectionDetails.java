/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.client.common.autoconfigure;

import java.util.Map;

import org.springframework.ai.mcp.client.common.autoconfigure.properties.McpSseClientProperties;
import org.springframework.boot.autoconfigure.service.connection.ConnectionDetails;

/**
 * Connection details for an MCP client.
 *
 * @author Eddú Meléndez
 */
public interface McpSseClientConnectionDetails extends ConnectionDetails {

	Map<String, McpSseClientProperties.SseParameters> getConnections();

}
