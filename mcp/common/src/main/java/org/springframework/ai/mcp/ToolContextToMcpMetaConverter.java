/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp;

import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.util.CollectionUtils;

/**
 * Strategy interface for converting a {@link ToolContext} to a map of metadata to be sent
 * as part of an MCP tool call.
 *
 * @author Christian Tzolov
 * @author YunKui Lu
 */
public interface ToolContextToMcpMetaConverter {

	/**
	 * Convert the given {@link ToolContext} to a Map<String, Object> as MCP tool call
	 * metadata.
	 * <p>
	 * The default implementation ignores the
	 * {@link McpToolUtils#TOOL_CONTEXT_MCP_EXCHANGE_KEY} entry and any entries with null
	 * values.
	 * @param toolContext the tool context to convert
	 * @return a map of metadata to be sent as part of the MCP tool call
	 */
	Map<String, Object> convert(ToolContext toolContext);

	static ToolContextToMcpMetaConverter defaultConverter() {

		return toolContext -> {
			if (toolContext == null || CollectionUtils.isEmpty(toolContext.getContext())) {
				return Map.of();
			}

			return toolContext.getContext()
				.entrySet()
				.stream()
				.filter(entry -> !McpToolUtils.TOOL_CONTEXT_MCP_EXCHANGE_KEY.equals(entry.getKey())
						&& entry.getValue() != null)
				.collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
		};
	}

	/**
	 * Static factory method to create a no-op converter that returns an empty map.
	 * @return a no-op converter
	 */
	static ToolContextToMcpMetaConverter noOp() {
		return toolContext -> Map.of();
	}

}
