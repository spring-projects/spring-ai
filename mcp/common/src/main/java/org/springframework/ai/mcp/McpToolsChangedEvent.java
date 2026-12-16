/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp;

import java.util.List;

import io.modelcontextprotocol.spec.McpSchema.Tool;

import org.springframework.context.ApplicationEvent;

/**
 * Event published when the MCP Tools have changed for a given MCP connection.
 *
 * @author Christian Tzolov
 */
public class McpToolsChangedEvent extends ApplicationEvent {

	private final String connectionName;

	private final List<Tool> tools;

	public McpToolsChangedEvent(String connectionName, List<Tool> tools) {
		super(connectionName);
		this.connectionName = connectionName;
		this.tools = tools;
	}

	public String getConnectionName() {
		return this.connectionName;
	}

	public List<Tool> getTools() {
		return this.tools;
	}

}
