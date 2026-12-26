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
import io.modelcontextprotocol.server.McpAsyncServerExchange;
import io.modelcontextprotocol.spec.McpError;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;

import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.context.DefaultMcpAsyncRequestContext;
import org.springframework.ai.mcp.annotation.context.McpAsyncRequestContext;

/**
 * Class for creating Function callbacks around tool methods.
 *
 * This class provides a way to convert methods annotated with {@link McpTool} into
 * callback functions that can be used to handle tool requests.
 *
 * @author Christian Tzolov
 */
public final class AsyncMcpToolMethodCallback
		extends AbstractAsyncMcpToolMethodCallback<McpAsyncServerExchange, McpAsyncRequestContext>
		implements BiFunction<McpAsyncServerExchange, CallToolRequest, Mono<CallToolResult>> {

	public AsyncMcpToolMethodCallback(ReturnMode returnMode, Method toolMethod, Object toolObject) {
		super(returnMode, toolMethod, toolObject);
	}

	/**
	 * Create a callback using the server's JSON mapper.
	 * @since 2.1.2
	 */
	public AsyncMcpToolMethodCallback(@Nullable McpJsonMapper jsonMapper, ReturnMode returnMode, Method toolMethod,
			Object toolObject) {
		super(jsonMapper, returnMode, toolMethod, toolObject);
	}

	/**
	 * @deprecated use {@link #AsyncMcpToolMethodCallback(ReturnMode, Method, Object)}.
	 * The {@code toolCallExceptionClass} argument is ignored: exception handling now
	 * follows the {@code @Tool} contract based on the exception type. Will be removed in
	 * 2.1.0.
	 */
	@Deprecated
	public AsyncMcpToolMethodCallback(ReturnMode returnMode, Method toolMethod, Object toolObject,
			Class<? extends Throwable> toolCallExceptionClass) {
		super(returnMode, toolMethod, toolObject, toolCallExceptionClass);
	}

	@Override
	protected boolean isExchangeOrContextType(Class<?> paramType) {
		return McpAsyncServerExchange.class.isAssignableFrom(paramType)
				|| McpAsyncRequestContext.class.isAssignableFrom(paramType)
				|| McpTransportContext.class.isAssignableFrom(paramType);
	}

	@Override
	protected McpAsyncRequestContext createRequestContext(McpAsyncServerExchange exchange, CallToolRequest request) {

		return DefaultMcpAsyncRequestContext.builder().request(request).exchange(exchange).build();
	}

	@Override
	protected McpTransportContext resolveTransportContext(McpAsyncServerExchange exchange) {
		return exchange.transportContext();
	}

	/**
	 * Apply the callback to the given request.
	 * <p>
	 * This method builds the arguments for the method call, invokes the method, and
	 * returns the result.
	 * @param exchange The server exchange context
	 * @param request The tool call request, must not be null
	 * @return The result of the method invocation
	 */
	@Override
	public Mono<CallToolResult> apply(McpAsyncServerExchange exchange, CallToolRequest request) {

		return validateRequest(request).then(Mono.defer(() -> {
			try {
				// Build arguments for the method call, passing the full request for
				// CallToolRequest parameter support
				Object[] args = this.buildMethodArguments(exchange, request.arguments(), request);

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
