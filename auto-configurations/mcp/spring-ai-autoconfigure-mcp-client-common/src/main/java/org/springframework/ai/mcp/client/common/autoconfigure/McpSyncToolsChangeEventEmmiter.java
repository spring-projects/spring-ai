/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.client.common.autoconfigure;

import io.modelcontextprotocol.client.McpClient.SyncSpec;
import io.modelcontextprotocol.util.Assert;

import org.springframework.ai.mcp.McpToolsChangedEvent;
import org.springframework.ai.mcp.customizer.McpClientCustomizer;
import org.springframework.context.ApplicationEventPublisher;

/**
 * Emits {@link McpToolsChangedEvent} when the MCP Tools have changed for a given MCP
 * connection.
 *
 * @author Christian Tzolov
 */
public class McpSyncToolsChangeEventEmmiter implements McpClientCustomizer<SyncSpec> {

	private final ApplicationEventPublisher applicationEventPublisher;

	public McpSyncToolsChangeEventEmmiter(ApplicationEventPublisher applicationEventPublisher) {
		Assert.notNull(applicationEventPublisher, "applicationEventPublisher must not be null");
		this.applicationEventPublisher = applicationEventPublisher;
	}

	@Override
	public void customize(String connectionName, SyncSpec spec) {
		spec.toolsChangeConsumer(
				tools -> this.applicationEventPublisher.publishEvent(new McpToolsChangedEvent(connectionName, tools)));

	}

}
