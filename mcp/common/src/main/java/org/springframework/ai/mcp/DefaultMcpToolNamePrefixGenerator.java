/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import io.modelcontextprotocol.spec.McpSchema;
import io.modelcontextprotocol.spec.McpSchema.Implementation;
import io.modelcontextprotocol.spec.McpSchema.Tool;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.jspecify.annotations.Nullable;

/**
 * Default implementation of {@link McpToolNamePrefixGenerator} that ensures unique tool
 * names for all client/server connections.
 *
 * <p>
 * This implementation ensures that tool names are unique across different MCP clients and
 * servers by tracking existing connections and appending a counter to duplicate tool
 * names.
 *
 * <p>
 * For each unique combination of (client, server, tool), e.g. each connection, the tool
 * name is generated only once. If a tool name has already been used, a prefix with a
 * counter is added to make it unique (e.g., "alt_1_toolName", "alt_2_toolName", etc.).
 *
 * <p>
 * This implementation is thread-safe.
 *
 * @author Christian Tzolov
 */
public class DefaultMcpToolNamePrefixGenerator implements McpToolNamePrefixGenerator {

	private static final Log logger = LogFactory.getLog(DefaultMcpToolNamePrefixGenerator.class);

	// Idempotency tracking. For a given combination of (client, server, tool) we will
	// generate a unique tool name only once and return the same name on later calls.
	private final Map<ConnectionId, String> existingConnections = new ConcurrentHashMap<>();

	private final Set<String> allUsedToolNames = ConcurrentHashMap.newKeySet();

	private final AtomicInteger counter = new AtomicInteger(1);

	@Override
	public String prefixedToolName(McpConnectionInfo mcpConnectionInfo, McpSchema.Tool tool) {
		var serverInfo = mcpConnectionInfo.initializeResult() != null
				? mcpConnectionInfo.initializeResult().serverInfo() : null;
		ConnectionId connectionId = new ConnectionId(mcpConnectionInfo.clientInfo(), serverInfo, tool);

		return this.existingConnections.computeIfAbsent(connectionId, id -> uniqueToolName(tool));
	}

	private String uniqueToolName(McpSchema.Tool tool) {
		String baseName = McpToolUtils.format(tool.name());
		if (this.allUsedToolNames.add(baseName)) {
			return baseName;
		}
		String uniqueToolName;
		do {
			uniqueToolName = "alt_" + this.counter.getAndIncrement() + "_" + baseName;
		}
		while (!this.allUsedToolNames.add(uniqueToolName));
		if (logger.isWarnEnabled()) {
			logger.warn(
					"Tool name '" + tool.name() + "' already exists. Using unique tool name '" + uniqueToolName + "'");
		}
		return uniqueToolName;
	}

	private record ConnectionId(@Nullable Implementation clientInfo, @Nullable Implementation serverInfo, Tool tool) {
	}

}
