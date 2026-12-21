/*
 * Copyright 2023-present the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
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
