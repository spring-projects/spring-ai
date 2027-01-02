/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.server.webflux.transport;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.modelcontextprotocol.spec.McpError;
import io.modelcontextprotocol.spec.McpSchema;
import org.jspecify.annotations.Nullable;

/**
 * Builds the JSON-RPC error responses that the server transports send to clients when
 * they reject a request before it has been correlated with a request id.
 * <p>
 * {@link McpError} is an exception: serializing it directly would write its stack trace
 * and other {@code Throwable} properties into the response body, and the result would not
 * be a JSON-RPC message. Only the JSON-RPC error object is sent instead.
 * <p>
 * {@link McpSchema.JSONRPCResponse} cannot be used for this, because it rejects a
 * {@code null} id, which is what JSON-RPC 2.0 prescribes when the id of the request
 * cannot be determined.
 */
final class JsonRpcErrors {

	private JsonRpcErrors() {
	}

	/**
	 * Wrap the JSON-RPC error of the given exception in a JSON-RPC error response with a
	 * {@code null} id.
	 * @param error the error to report to the client
	 * @return the response body to send
	 */
	static ErrorResponse of(McpError error) {
		return new ErrorResponse(McpSchema.JSONRPC_VERSION, null, error.getJsonRpcError());
	}

	/**
	 * JSON-RPC error response body. The {@code id} is always written, even when it is
	 * {@code null}, regardless of the default inclusion configured on the mapper.
	 */
	record ErrorResponse(@JsonProperty("jsonrpc") String jsonrpc,
			@JsonProperty("id") @JsonInclude(JsonInclude.Include.ALWAYS) @Nullable Object id,
			@JsonProperty("error") McpSchema.JSONRPCResponse.JSONRPCError error) {
	}

}
