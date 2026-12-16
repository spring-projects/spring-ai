/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.server.common.autoconfigure;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import org.springframework.ai.mcp.AsyncMcpToolCallback;
import org.springframework.ai.mcp.SyncMcpToolCallback;
import org.springframework.ai.mcp.modern.client.AsyncModernMcpToolCallback;
import org.springframework.ai.mcp.modern.client.AsyncModernMcpToolCallbackProvider;
import org.springframework.ai.mcp.modern.client.SyncModernMcpToolCallback;
import org.springframework.ai.mcp.modern.client.SyncModernMcpToolCallbackProvider;
import org.springframework.ai.mcp.server.common.autoconfigure.properties.McpServerProperties;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.beans.factory.ObjectProvider;

/**
 * @author Daniel Garnier-Moiroux
 */
final class ToolCallbackUtils {

	private static final Log log = LogFactory.getLog(ToolCallbackUtils.class);

	private ToolCallbackUtils() {
	}

	static List<ToolCallback> aggregateToolCallbacks(ObjectProvider<List<ToolCallback>> toolCalls,
			List<ToolCallback> toolCallbackList, ObjectProvider<List<ToolCallbackProvider>> tcbProviderList,
			ObjectProvider<ToolCallbackProvider> tcbProviders, boolean includeMcpTools) {
		var allToolCallbacks = Stream.concat(toolCalls.stream().flatMap(List::stream), toolCallbackList.stream())
			.filter(toolCallback -> includeMcpTools || !isMcpToolCallback(toolCallback));

		var allCallbackProviders = Stream.concat(tcbProviderList.stream().flatMap(List::stream), tcbProviders.stream());
		AtomicBoolean hasExcludedToolProvider = new AtomicBoolean(false);
		var filteredProviders = allCallbackProviders.filter(provider -> {
			var includeProvider = includeMcpTools || !isMcpToolProvider(provider);
			if (!includeProvider) {
				hasExcludedToolProvider.set(true);
			}
			return includeProvider;
		}).distinct();
		var toolCallbacksFromProviders = filteredProviders.map(pr -> List.of(pr.getToolCallbacks()))
			.flatMap(List::stream)
			.filter(Objects::nonNull);

		var toolCallbacks = Stream.concat(allToolCallbacks, toolCallbacksFromProviders).toList();

		// After consuming all the streams, log if we have excluded MCP tools
		if (log.isWarnEnabled() && hasExcludedToolProvider.get()) {
			log.warn(
					"Found MCP Clients. The MCP Client tools will not be exposed by the MCP Server. If you would like to expose the tools, set "
							+ McpServerProperties.CONFIG_PREFIX + ".expose-mcp-client-tools=true.");
		}
		return toolCallbacks;
	}

	static boolean isMcpToolCallback(ToolCallback toolCallback) {
		return (toolCallback instanceof SyncMcpToolCallback) || (toolCallback instanceof AsyncMcpToolCallback)
				|| (toolCallback instanceof SyncModernMcpToolCallback)
				|| (toolCallback instanceof AsyncModernMcpToolCallback);
	}

	static boolean isMcpToolProvider(ToolCallbackProvider tcbp) {
		return (tcbp instanceof org.springframework.ai.mcp.SyncMcpToolCallbackProvider)
				|| (tcbp instanceof org.springframework.ai.mcp.AsyncMcpToolCallbackProvider)
				|| (tcbp instanceof SyncModernMcpToolCallbackProvider)
				|| (tcbp instanceof AsyncModernMcpToolCallbackProvider);
	}

}
