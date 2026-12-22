/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.modern;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import io.modelcontextprotocol.json.jackson3.JacksonMcpJsonMapper;
import io.modelcontextprotocol.modern.McpSchema.Annotations;
import io.modelcontextprotocol.modern.McpSchema.CallToolRequest;
import io.modelcontextprotocol.modern.McpSchema.CallToolResult;
import io.modelcontextprotocol.modern.McpSchema.ImageContent;
import io.modelcontextprotocol.modern.McpSchema.MetaKeys;
import io.modelcontextprotocol.modern.McpSchema.Role;
import io.modelcontextprotocol.modern.McpSchema.TextContent;
import io.modelcontextprotocol.modern.McpSchema.Tool;
import io.modelcontextprotocol.modern.server.McpAsyncResponse;
import io.modelcontextprotocol.modern.server.McpRequestContext;
import io.modelcontextprotocol.modern.server.McpSyncResponse;
import io.modelcontextprotocol.modern.server.feature.McpAsyncTool;
import io.modelcontextprotocol.modern.server.feature.McpSyncTool;
import org.jspecify.annotations.Nullable;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.util.JacksonUtils;
import org.springframework.ai.util.JsonHelper;
import org.springframework.util.Assert;
import org.springframework.util.MimeType;

/**
 * Exposes Spring AI {@link ToolCallback}s as tools of a 2026-07-28 MCP server.
 * <p>
 * The {@link McpRequestContext} of the current call is available to the callback
 * through the {@link ToolContext} under the
 * {@link #TOOL_CONTEXT_MCP_REQUEST_CONTEXT_KEY} key, and the custom {@code _meta}
 * entries sent by the MCP client are available under their own keys
 * (protocol-reserved keys are excluded). It deliberately does not reuse the legacy
 * exchange key, whose accessor casts to the session-based exchange type.
 * <p>
 * A {@link ToolCallback} blocks, so the asynchronous tools run it through
 * {@link McpModernAsyncUtils#fromBlocking}: on the calling thread when the request is
 * served blocking, on {@code boundedElastic} otherwise.
 *
 * @author Christian Tzolov
 * @since 2.1.0
 */
public final class McpModernToolUtils {

	/**
	 * The {@link ToolContext} key under which the {@link McpRequestContext} of the
	 * current call is exposed to {@link ToolCallback}s.
	 */
	public static final String TOOL_CONTEXT_MCP_REQUEST_CONTEXT_KEY = "mcpRequestContext";

	private static final JsonHelper jsonHelper = new JsonHelper();

	private McpModernToolUtils() {
	}

	/**
	 * Converts the given callbacks to modern tools.
	 * @param toolCallbacks the callbacks to expose
	 * @return one tool per callback
	 */
	public static List<McpSyncTool> toSyncTools(List<ToolCallback> toolCallbacks) {
		Assert.notNull(toolCallbacks, "toolCallbacks must not be null");
		return toolCallbacks.stream().map(McpModernToolUtils::toSyncTool).toList();
	}

	public static List<McpSyncTool> toSyncTools(ToolCallback... toolCallbacks) {
		return toSyncTools(List.of(toolCallbacks));
	}

	public static McpSyncTool toSyncTool(ToolCallback toolCallback) {
		return toSyncTool(toolCallback, null);
	}

	/**
	 * Converts a Spring AI {@link ToolCallback} to a modern tool. The tool definition is
	 * built from the callback's name, description and input schema. The callback's text
	 * result becomes the tool's text content, or an image content when an image MIME type
	 * is given.
	 * @param toolCallback the callback to expose
	 * @param mimeType the MIME type of the callback's output, or {@code null} for text
	 * @return the tool
	 */
	public static McpSyncTool toSyncTool(ToolCallback toolCallback, @Nullable MimeType mimeType) {
		Assert.notNull(toolCallback, "toolCallback must not be null");
		return McpSyncTool.of(definition(toolCallback),
				(context, request) -> McpSyncResponse.result(call(toolCallback, mimeType, context, request)));
	}

	/**
	 * Converts the given callbacks to asynchronous modern tools.
	 * @param toolCallbacks the callbacks to expose
	 * @return one tool per callback
	 * @since 2.1.0
	 */
	public static List<McpAsyncTool> toAsyncTools(List<ToolCallback> toolCallbacks) {
		Assert.notNull(toolCallbacks, "toolCallbacks must not be null");
		return toolCallbacks.stream().map(McpModernToolUtils::toAsyncTool).toList();
	}

	/**
	 * @since 2.1.0
	 */
	public static List<McpAsyncTool> toAsyncTools(ToolCallback... toolCallbacks) {
		return toAsyncTools(List.of(toolCallbacks));
	}

	/**
	 * @since 2.1.0
	 */
	public static McpAsyncTool toAsyncTool(ToolCallback toolCallback) {
		return toAsyncTool(toolCallback, null);
	}

	/**
	 * Converts a Spring AI {@link ToolCallback} to an asynchronous modern tool, the twin
	 * of {@link #toSyncTool(ToolCallback, MimeType)}. The callback blocks, so it runs
	 * through {@link McpModernAsyncUtils#fromBlocking}.
	 * @param toolCallback the callback to expose
	 * @param mimeType the MIME type of the callback's output, or {@code null} for text
	 * @return the tool
	 * @since 2.1.0
	 */
	public static McpAsyncTool toAsyncTool(ToolCallback toolCallback, @Nullable MimeType mimeType) {
		Assert.notNull(toolCallback, "toolCallback must not be null");
		return McpAsyncTool.of(definition(toolCallback), (context, request) -> McpModernAsyncUtils.fromBlocking(context,
				() -> McpAsyncResponse.result(call(toolCallback, mimeType, context, request))));
	}

	/**
	 * Retrieves the {@link McpRequestContext} of the current tool call from the
	 * {@link ToolContext}, if the callback is being invoked by a modern MCP server.
	 * @param toolContext the tool context passed to the callback
	 * @return the request context, or {@code null} when the callback is not being invoked
	 * by a modern MCP server
	 */
	public static @Nullable McpRequestContext getMcpRequestContext(@Nullable ToolContext toolContext) {
		if (toolContext == null || toolContext.getContext() == null) {
			return null;
		}
		return toolContext.getContext().get(TOOL_CONTEXT_MCP_REQUEST_CONTEXT_KEY) instanceof McpRequestContext ctx ? ctx
				: null;
	}

	/**
	 * Builds the {@link ToolContext} entries for a tool call: the custom
	 * {@code _meta} entries sent by the MCP client (protocol-reserved keys are
	 * excluded), plus the request context under
	 * {@link #TOOL_CONTEXT_MCP_REQUEST_CONTEXT_KEY}. The request context entry wins
	 * over a {@code _meta} entry with the same key.
	 */
	private static Map<String, Object> toolContextMap(McpRequestContext context,
			@Nullable Map<String, Object> meta) {
		Map<String, Object> toolContext = new HashMap<>();
		if (meta != null) {
			meta.forEach((key, value) -> {
				if (value != null && !isProtocolMetaKey(key)) {
					toolContext.put(key, value);
				}
			});
		}
		toolContext.put(TOOL_CONTEXT_MCP_REQUEST_CONTEXT_KEY, context);
		return toolContext;
	}

	/**
	 * Whether a {@code _meta} key is reserved by the MCP protocol itself (the
	 * progress token and the {@code io.modelcontextprotocol/} namespace, which
	 * carries the protocol version and the client capabilities) rather than a
	 * custom entry sent by the client.
	 */
	private static boolean isProtocolMetaKey(String key) {
		return MetaKeys.PROGRESS_TOKEN.equals(key) || key.startsWith("io.modelcontextprotocol/");
	}

	private static Tool definition(ToolCallback toolCallback) {
		var definition = toolCallback.getToolDefinition();
		return Tool
			.builder(definition.name(), new JacksonMcpJsonMapper(JacksonUtils.getDefaultJsonMapper()),
					definition.inputSchema())
			.description(definition.description())
			.build();
	}

	private static CallToolResult call(ToolCallback toolCallback, @Nullable MimeType mimeType,
			McpRequestContext context, CallToolRequest request) {
		try {
			Map<String, Object> arguments = request.arguments() != null ? request.arguments() : Map.of();
			String callResult = toolCallback.call(jsonHelper.toJson(arguments),
					new ToolContext(toolContextMap(context, request.meta())));
			if (mimeType != null && mimeType.toString().startsWith("image")) {
				Annotations annotations = Annotations.builder().audience(List.of(Role.ASSISTANT)).build();
				return CallToolResult.builder()
					.addContent(ImageContent.builder(callResult, mimeType.toString()).annotations(annotations).build())
					.isError(false)
					.build();
			}
			return CallToolResult.builder().addContent(TextContent.builder(callResult).build()).isError(false).build();
		}
		catch (Exception e) {
			String message = e.getMessage() != null ? e.getMessage() : e.getClass().getName();
			return CallToolResult.builder().addContent(TextContent.builder(message).build()).isError(true).build();
		}
	}

}
