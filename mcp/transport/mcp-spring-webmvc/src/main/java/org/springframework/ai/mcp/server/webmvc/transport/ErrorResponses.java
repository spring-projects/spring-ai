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

package org.springframework.ai.mcp.server.webmvc.transport;

import java.util.LinkedHashMap;
import java.util.Map;

import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.spec.McpError;
import io.modelcontextprotocol.spec.McpSchema;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.function.ServerResponse;

/**
 * Builds the HTTP error responses of the Web MVC server transports.
 *
 * <p>
 * An {@link McpError} must never be handed to {@link ServerResponse#body(Object)}: it is
 * a {@link RuntimeException}, so a message converter serialises the exception bean and
 * discloses its message, its cause and the whole stack trace, with class names, source
 * file names and line numbers. Both the error code and the message the client is entitled
 * to live in {@link McpError#getJsonRpcError()}.
 *
 * <p>
 * The JSON-RPC envelope is assembled field by field rather than with
 * {@link McpSchema.JSONRPCResponse} because that record rejects a {@code null} id, while
 * the transports refuse the requests covered here before an id can be read from the body.
 * <a href="https://www.jsonrpc.org/specification">JSON-RPC 2.0</a> prescribes
 * {@code null} for exactly that situation: "If there was an error in detecting the id in
 * the Request object (e.g. Parse error/Invalid Request), it MUST be Null".
 *
 * @author 1chengfengyu
 */
final class ErrorResponses {

	private ErrorResponses() {
	}

	/**
	 * Returns a response whose body is a JSON-RPC error object carrying the given code
	 * and message, and nothing else. The diagnostic information about the failure stays
	 * on the server, where the transports already log it.
	 * @param jsonMapper the mapper used to serialise the payload
	 * @param status the HTTP status to answer with
	 * @param code the JSON-RPC error code
	 * @param message the description sent to the client
	 * @return the error response
	 */
	static ServerResponse jsonRpcError(McpJsonMapper jsonMapper, HttpStatus status, int code, String message) {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("jsonrpc", McpSchema.JSONRPC_VERSION);
		body.put("id", null);
		body.put("error", new McpSchema.JSONRPCResponse.JSONRPCError(code, message));
		return ServerResponse.status(status)
			.contentType(MediaType.APPLICATION_JSON)
			.body(ModernTransportSupport.toJson(jsonMapper, body));
	}

}
