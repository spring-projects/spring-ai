/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.client.common.autoconfigure;

import java.util.Map;

import org.springframework.ai.mcp.client.common.autoconfigure.properties.McpSseClientProperties;

@Deprecated(since = "2.0.0", forRemoval = true)
public class PropertiesMcpSseClientConnectionDetails implements McpSseClientConnectionDetails {

	private final McpSseClientProperties properties;

	public PropertiesMcpSseClientConnectionDetails(McpSseClientProperties properties) {
		this.properties = properties;
	}

	@Override
	public Map<String, McpSseClientProperties.SseParameters> getConnections() {
		return this.properties.getConnections();
	}

}
