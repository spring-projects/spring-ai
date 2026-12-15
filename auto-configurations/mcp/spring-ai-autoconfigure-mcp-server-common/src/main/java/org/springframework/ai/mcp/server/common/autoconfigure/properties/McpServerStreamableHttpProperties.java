/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.server.common.autoconfigure.properties;

import java.time.Duration;

import org.jspecify.annotations.Nullable;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.Assert;

/**
 * @author Christian Tzolov
 */
@ConfigurationProperties(McpServerStreamableHttpProperties.CONFIG_PREFIX)
public class McpServerStreamableHttpProperties {

	public static final String CONFIG_PREFIX = "spring.ai.mcp.server.streamable-http";

	/**
	 */
	private String mcpEndpoint = "/mcp";

	/**
	 * The duration to keep the connection alive.
	 */
	private @Nullable Duration keepAliveInterval;

	private boolean disallowDelete;

	public String getMcpEndpoint() {
		return this.mcpEndpoint;
	}

	public void setMcpEndpoint(String mcpEndpoint) {
		Assert.hasText(mcpEndpoint, "MCP endpoint must not be empty");
		this.mcpEndpoint = mcpEndpoint;
	}

	public void setKeepAliveInterval(@Nullable Duration keepAliveInterval) {
		Assert.notNull(keepAliveInterval, "Keep-alive interval must not be null");
		this.keepAliveInterval = keepAliveInterval;
	}

	public @Nullable Duration getKeepAliveInterval() {
		return this.keepAliveInterval;
	}

	public boolean isDisallowDelete() {
		return this.disallowDelete;
	}

	public void setDisallowDelete(boolean disallowDelete) {
		this.disallowDelete = disallowDelete;
	}

}
