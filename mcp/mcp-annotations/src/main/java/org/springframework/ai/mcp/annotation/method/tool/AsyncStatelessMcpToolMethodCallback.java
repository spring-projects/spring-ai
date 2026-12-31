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
import reactor.core.publisher.Mono;

import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.context.McpAsyncRequestContext;

/**
 * Class for creating Function callbacks around async stateless tool methods.
 *
 * This class provides a way to convert methods annotated with {@link McpTool} into
 * callback functions that can be used to handle tool requests asynchronously in a
 * stateless manner using McpTransportContext.
 *
 * @author Christian Tzolov
 */
public final class AsyncStatelessMcpToolMethodCallback
		extends AbstractAsyncMcpToolMethodCallback<McpTransportContext, McpAsyncRequestContext>
		implements BiFunction<McpTransportContext, CallToolRequest, Mono<CallToolResult>> {

	public AsyncStatelessMcpToolMethodCallback(ReturnMode returnMode, java.lang.reflect.Method toolMethod,
			Object toolObject) {
		super(returnMode, toolMethod, toolObject);
	}

	/**
	 * Create a callback using the server's JSON mapper.
	 * @since 2.1.2
	 */
	public AsyncStatelessMcpToolMethodCallback(@Nullable McpJsonMapper jsonMapper, ReturnMode returnMode,
			Method toolMethod, Object toolObject) {
		super(jsonMapper, returnMode, toolMethod, toolObject);
	}

	/**
	 * @deprecated use
	 * {@link #AsyncStatelessMcpToolMethodCallback(ReturnMode, java.lang.reflect.Method, Object)}.
	 * The {@code toolCallExceptionClass} argument is ignored: exception handling now
	 * follows the {@code @Tool} contract based on the exception type. Will be removed in
	 * 2.1.0.
	 */
	@Deprecated
	public AsyncStatelessMcpToolMethodCallback(ReturnMode returnMode, java.lang.reflect.Method toolMethod,
			Object toolObject, Class<? extends Throwable> toolCallExceptionClass) {
		super(returnMode, toolMethod, toolObject, toolCallExceptionClass);
	}

	@Override
	protected boolean isExchangeOrContextType(Class<?> paramType) {
		return McpTransportContext.class.isAssignableFrom(paramType)
				|| McpAsyncRequestContext.class.isAssignableFrom(paramType);
	}

	@Override
	protected McpAsyncRequestContext createRequestContext(McpTransportContext exchange, CallToolRequest request) {
		throw new UnsupportedOperationException(
				"Stateless tool methods do not support McpAsyncRequestContext parameter.");
	}

	@Override
	protected McpTransportContext resolveTransportContext(McpTransportContext context) {
		return context;
	}

	/**
	 * Apply the callback to the given request.
	 * <p>
	 * This method builds the arguments for the method call, invokes the method, and
	 * returns the result asynchronously.
	 * @param mcpTransportContext The transport context
	 * @param request The tool call request, must not be null
	 * @return A Mono containing the result of the method invocation
	 */
	@Override
	public Mono<CallToolResult> apply(McpTransportContext mcpTransportContext, CallToolRequest request) {

		return validateRequest(request).then(Mono.defer(() -> {
			try {
				// Build arguments for the method call
				Object[] args = this.buildMethodArguments(mcpTransportContext, request.arguments(), request);

				// Invoke the method
				Object result = this.callMethod(args);

				// Handle reactive types - method return types should always be reactive
				return this.convertToCallToolResult(result);

			}
			catch (UndeclaredThrowableException e) {
				return Mono.error(e);
			}
			// McpError extends RuntimeException — this catch must precede the plain
			// RuntimeException catch below, or McpError would be silently swallowed into
			// an error CallToolResult instead of propagating as a hard failure.
			catch (McpError e) {
				// A protocol-level error (e.g. URL elicitation) carries MCP semantics
				// that must reach the protocol layer, so it bubbles up rather than being
				// conveyed to the model as an error result.
				return Mono.error(e);
			}
			catch (RuntimeException e) {
				return this.createAsyncErrorResult(e);
			}
		}));
	}

}
