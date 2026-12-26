/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.annotation.method.tool;

import java.lang.reflect.Method;
import java.lang.reflect.UndeclaredThrowableException;
import java.util.function.BiFunction;

import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.spec.McpError;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import org.jspecify.annotations.Nullable;

import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.context.McpSyncRequestContext;

/**
 * Class for creating Function callbacks around tool methods.
 *
 * This class provides a way to convert methods annotated with {@link McpTool} into
 * callback functions that can be used to handle tool requests.
 *
 * @author James Ward
 * @author Christian Tzolov
 */
public final class SyncStatelessMcpToolMethodCallback
		extends AbstractSyncMcpToolMethodCallback<McpTransportContext, McpSyncRequestContext>
		implements BiFunction<McpTransportContext, CallToolRequest, CallToolResult> {

	public SyncStatelessMcpToolMethodCallback(ReturnMode returnMode, java.lang.reflect.Method toolMethod,
			Object toolObject) {
		super(returnMode, toolMethod, toolObject);
	}

	/**
	 * Create a callback using the server's JSON mapper.
	 * @since 2.1.2
	 */
	public SyncStatelessMcpToolMethodCallback(@Nullable McpJsonMapper jsonMapper, ReturnMode returnMode,
			Method toolMethod, Object toolObject) {
		super(jsonMapper, returnMode, toolMethod, toolObject);
	}

	/**
	 * @deprecated use
	 * {@link #SyncStatelessMcpToolMethodCallback(ReturnMode, java.lang.reflect.Method, Object)}.
	 * The {@code toolCallExceptionClass} argument is ignored: exception handling now
	 * follows the {@code @Tool} contract based on the exception type. Will be removed in
	 * 2.1.0.
	 */
	@Deprecated
	public SyncStatelessMcpToolMethodCallback(ReturnMode returnMode, java.lang.reflect.Method toolMethod,
			Object toolObject, Class<? extends Throwable> toolCallExceptionClass) {
		super(returnMode, toolMethod, toolObject, toolCallExceptionClass);
	}

	@Override
	protected boolean isExchangeOrContextType(Class<?> paramType) {
		return McpTransportContext.class.isAssignableFrom(paramType)
				|| McpSyncRequestContext.class.isAssignableFrom(paramType);
	}

	@Override
	protected McpSyncRequestContext createRequestContext(McpTransportContext exchange, CallToolRequest request) {
		throw new UnsupportedOperationException(
				"Stateless tool methods do not support McpSyncRequestContext parameter.");
	}

	@Override
	protected McpTransportContext resolveTransportContext(McpTransportContext context) {
		return context;
	}

	@Override
	public CallToolResult apply(McpTransportContext mcpTransportContext, CallToolRequest callToolRequest) {
		validateSyncRequest(callToolRequest);

		try {
			// Build arguments for the method call
			Object[] args = this.buildMethodArguments(mcpTransportContext, callToolRequest.arguments(),
					callToolRequest);

			// Invoke the method
			Object result = this.callMethod(args);

			// Return the processed result
			return this.processResult(result);
		}
		catch (UndeclaredThrowableException e) {
			throw e;
		}
		// McpError extends RuntimeException — this catch must precede the plain
		// RuntimeException catch below, or McpError would be silently swallowed into
		// an error CallToolResult instead of propagating as a hard failure.
		catch (McpError e) {
			// A protocol-level error (e.g. URL elicitation) carries MCP semantics that
			// must reach the protocol layer, so it bubbles up rather than being conveyed
			// to the model as an error result.
			throw e;
		}
		catch (RuntimeException e) {
			return this.createSyncErrorResult(e);
		}
	}

}
