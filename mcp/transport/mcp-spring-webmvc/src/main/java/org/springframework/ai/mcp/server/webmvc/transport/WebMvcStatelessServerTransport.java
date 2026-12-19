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

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.server.McpStatelessServerHandler;
import io.modelcontextprotocol.server.McpTransportContextExtractor;
import io.modelcontextprotocol.server.transport.ServerTransportSecurityException;
import io.modelcontextprotocol.server.transport.ServerTransportSecurityValidator;
import io.modelcontextprotocol.spec.McpSchema;
import io.modelcontextprotocol.spec.McpStatelessServerTransport;
import io.modelcontextprotocol.util.Assert;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.server.ContentTooLargeException;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.RouterFunctions;
import org.springframework.web.servlet.function.ServerRequest;
import org.springframework.web.servlet.function.ServerResponse;

/**
 * Implementation of a WebMVC based {@link McpStatelessServerTransport}.
 *
 * <p>
 * This is the non-reactive version of
 * {@link io.modelcontextprotocol.server.transport.WebFluxStatelessServerTransport}
 *
 * @author Christian Tzolov
 */
public final class WebMvcStatelessServerTransport implements McpStatelessServerTransport {

	private static final Log logger = LogFactory.getLog(WebMvcStatelessServerTransport.class);

	private final McpJsonMapper jsonMapper;

	private final String mcpEndpoint;

	private final RouterFunction<ServerResponse> routerFunction;

	private @Nullable McpStatelessServerHandler mcpHandler;

	private McpTransportContextExtractor<ServerRequest> contextExtractor;

	private volatile boolean isClosing = false;

	/**
	 * Security validator for validating HTTP requests.
	 */
	private final ServerTransportSecurityValidator securityValidator;

	/**
	 * Maximum size, in bytes, of a single request body accepted by this transport.
	 */
	private final int maxRequestSize;

	private WebMvcStatelessServerTransport(McpJsonMapper jsonMapper, String mcpEndpoint,
			McpTransportContextExtractor<ServerRequest> contextExtractor,
			ServerTransportSecurityValidator securityValidator, int maxRequestSize) {
		Assert.notNull(jsonMapper, "jsonMapper must not be null");
		Assert.notNull(mcpEndpoint, "mcpEndpoint must not be null");
		Assert.notNull(contextExtractor, "contextExtractor must not be null");
		Assert.notNull(securityValidator, "Security validator must not be null");
		Assert.isTrue(maxRequestSize > 0, "maxRequestSize must be positive");

		this.jsonMapper = jsonMapper;
		this.mcpEndpoint = mcpEndpoint;
		this.contextExtractor = contextExtractor;
		this.securityValidator = securityValidator;
		this.maxRequestSize = maxRequestSize;
		this.routerFunction = RouterFunctions.route()
			.GET(this.mcpEndpoint, this::handleGet)
			.POST(this.mcpEndpoint, this::handlePost)
			.build();
	}

	@Override
	public void setMcpHandler(McpStatelessServerHandler mcpHandler) {
		this.mcpHandler = mcpHandler;
	}

	@Override
	public Mono<Void> closeGracefully() {
		return Mono.fromRunnable(() -> this.isClosing = true);
	}

	/**
	 * Returns the WebMVC router function that defines the transport's HTTP endpoints.
	 * This router function should be integrated into the application's web configuration.
	 *
	 * <p>
	 * The router function defines one endpoint handling two HTTP methods:
	 * <ul>
	 * <li>GET {messageEndpoint} - Unsupported, returns 405 METHOD NOT ALLOWED</li>
	 * <li>POST {messageEndpoint} - For handling client requests and notifications</li>
	 * </ul>
	 * @return The configured {@link RouterFunction} for handling HTTP requests
	 */
	public RouterFunction<ServerResponse> getRouterFunction() {
		return this.routerFunction;
	}

	private ServerResponse handleGet(ServerRequest request) {
		return ServerResponse.status(HttpStatus.METHOD_NOT_ALLOWED).build();
	}

	private ServerResponse handlePost(ServerRequest request) {
		if (this.isClosing) {
			return ServerResponse.status(HttpStatus.SERVICE_UNAVAILABLE).body("Server is shutting down");
		}

		try {
			var headers = HeaderUtils.collectHeaders(request);
			this.securityValidator.validateHeaders(headers);
		}
		catch (ServerTransportSecurityException e) {
			var message = e.getMessage() != null ? e.getMessage() : "";
			return ServerResponse.status(e.getStatusCode()).body(message);
		}

		McpTransportContext transportContext = this.contextExtractor.extract(request);

		List<MediaType> acceptHeaders = request.headers().asHttpHeaders().getAccept();
		if (!(acceptHeaders.contains(MediaType.APPLICATION_JSON)
				&& acceptHeaders.contains(MediaType.TEXT_EVENT_STREAM))) {
			return ServerResponse.badRequest().build();
		}

		var handler = this.mcpHandler;
		if (handler == null) {
			return errorResponse(HttpStatus.INTERNAL_SERVER_ERROR, McpSchema.ErrorCodes.INTERNAL_ERROR,
					"MCP handler not configured");
		}

		try {
			String body = RequestBodyUtils.readBody(request, this.maxRequestSize);
			McpSchema.JSONRPCMessage message = McpSchema.deserializeJsonRpcMessage(this.jsonMapper, body);

			if (message instanceof McpSchema.JSONRPCRequest jsonrpcRequest) {
				try {
					McpSchema.JSONRPCResponse jsonrpcResponse = handler.handleRequest(transportContext, jsonrpcRequest)
						.contextWrite(ctx -> ctx.put(McpTransportContext.KEY, transportContext))
						.block();
					String json = this.jsonMapper.writeValueAsString(jsonrpcResponse);
					return ServerResponse.ok().contentType(MediaType.APPLICATION_JSON).body(json);
				}
				catch (Exception e) {
					if (logger.isErrorEnabled()) {
						logger.error("Failed to handle request: " + e.getMessage());
					}
					return errorResponse(HttpStatus.INTERNAL_SERVER_ERROR, McpSchema.ErrorCodes.INTERNAL_ERROR,
							"Failed to handle request. Check server logs for details.");
				}
			}
			else if (message instanceof McpSchema.JSONRPCNotification jsonrpcNotification) {
				try {
					handler.handleNotification(transportContext, jsonrpcNotification)
						.contextWrite(ctx -> ctx.put(McpTransportContext.KEY, transportContext))
						.block();
					return ServerResponse.accepted().build();
				}
				catch (Exception e) {
					if (logger.isErrorEnabled()) {
						logger.error("Failed to handle notification: " + e.getMessage());
					}
					return errorResponse(HttpStatus.INTERNAL_SERVER_ERROR, McpSchema.ErrorCodes.INTERNAL_ERROR,
							"Failed to handle notification. Check server logs for details.");
				}
			}
			else {
				return errorResponse(HttpStatus.BAD_REQUEST, McpSchema.ErrorCodes.INVALID_REQUEST,
						"The server accepts either requests or notifications");
			}
		}
		catch (ContentTooLargeException e) {
			if (logger.isWarnEnabled()) {
				logger.warn(
						"Rejected request: body exceeds the maximum allowed size of " + this.maxRequestSize + " bytes");
			}
			return ServerResponse.status(HttpStatus.CONTENT_TOO_LARGE).build();
		}
		catch (IllegalArgumentException | IOException e) {
			if (logger.isErrorEnabled()) {
				logger.error("Failed to deserialize message: " + e.getMessage());
			}
			return errorResponse(HttpStatus.BAD_REQUEST, McpSchema.ErrorCodes.INVALID_REQUEST,
					"Invalid message format");
		}
		catch (Exception e) {
			if (logger.isErrorEnabled()) {
				logger.error("Unexpected error handling message: " + e.getMessage());
			}
			return errorResponse(HttpStatus.INTERNAL_SERVER_ERROR, McpSchema.ErrorCodes.INTERNAL_ERROR,
					"Internal server error. Check server logs for details.");
		}
	}

	/**
	 * Builds an error response carrying a JSON-RPC error object. The error must not be
	 * written as an exception instance, as serializing it would expose the server stack
	 * trace and other exception internals to the client.
	 */
	private ServerResponse errorResponse(HttpStatus status, int code, String message) {
		// A map is used instead of McpSchema.JSONRPCResponse, which rejects the null
		// id that JSON-RPC prescribes for errors that cannot be correlated to a request.
		Map<String, Object> error = new LinkedHashMap<>();
		error.put("jsonrpc", McpSchema.JSONRPC_VERSION);
		error.put("id", null);
		error.put("error", Map.of("code", code, "message", message));
		try {
			String json = this.jsonMapper.writeValueAsString(error);
			return ServerResponse.status(status).contentType(MediaType.APPLICATION_JSON).body(json);
		}
		catch (IOException e) {
			if (logger.isErrorEnabled()) {
				logger.error("Failed to serialize error response: " + e.getMessage());
			}
			return ServerResponse.status(status).body(message);
		}
	}

	/**
	 * Create a builder for the server.
	 * @return a fresh {@link Builder} instance.
	 */
	public static Builder builder() {
		return new Builder();
	}

	/**
	 * Builder for creating instances of {@link WebMvcStatelessServerTransport}.
	 * <p>
	 * This builder provides a fluent API for configuring and creating instances of
	 * WebMvcStatelessServerTransport with custom settings.
	 */
	public final static class Builder {

		private @Nullable McpJsonMapper jsonMapper;

		private String mcpEndpoint = "/mcp";

		private McpTransportContextExtractor<ServerRequest> contextExtractor = serverRequest -> McpTransportContext.EMPTY;

		private ServerTransportSecurityValidator securityValidator = ServerTransportSecurityValidator.NOOP;

		private int maxRequestSize = RequestBodyUtils.DEFAULT_MAX_REQUEST_SIZE;

		private Builder() {
			// used by a static method
		}

		/**
		 * Sets the ObjectMapper to use for JSON serialization/deserialization of MCP
		 * messages.
		 * @param jsonMapper The ObjectMapper instance. Must not be null.
		 * @return this builder instance
		 * @throws IllegalArgumentException if jsonMapper is null
		 */
		public Builder jsonMapper(McpJsonMapper jsonMapper) {
			Assert.notNull(jsonMapper, "ObjectMapper must not be null");
			this.jsonMapper = jsonMapper;
			return this;
		}

		/**
		 * Sets the endpoint URI where clients should send their JSON-RPC messages.
		 * @param messageEndpoint The message endpoint URI. Must not be null.
		 * @return this builder instance
		 * @throws IllegalArgumentException if messageEndpoint is null
		 */
		public Builder messageEndpoint(String messageEndpoint) {
			Assert.notNull(messageEndpoint, "Message endpoint must not be null");
			this.mcpEndpoint = messageEndpoint;
			return this;
		}

		/**
		 * Sets the context extractor that allows providing the MCP feature
		 * implementations to inspect HTTP transport level metadata that was present at
		 * HTTP request processing time. This allows extracting custom headers and other
		 * useful data for use during execution later on in the process.
		 * @param contextExtractor The contextExtractor to fill in a
		 * {@link McpTransportContext}.
		 * @return this builder instance
		 * @throws IllegalArgumentException if contextExtractor is null
		 */
		public Builder contextExtractor(McpTransportContextExtractor<ServerRequest> contextExtractor) {
			Assert.notNull(contextExtractor, "Context extractor must not be null");
			this.contextExtractor = contextExtractor;
			return this;
		}

		/**
		 * Sets the security validator for validating HTTP requests.
		 * @param securityValidator The security validator to use. Must not be null.
		 * @return this builder instance
		 * @throws IllegalArgumentException if securityValidator is null
		 */
		public Builder securityValidator(ServerTransportSecurityValidator securityValidator) {
			Assert.notNull(securityValidator, "Security validator must not be null");
			this.securityValidator = securityValidator;
			return this;
		}

		/**
		 * Sets the maximum size, in bytes, of a single request body accepted by this
		 * transport. Requests whose body exceeds this size are rejected with a 413
		 * (Content Too Large) response. Defaults to 16 MiB.
		 * @param maxRequestSize The maximum request body size, in bytes. Must be
		 * positive.
		 * @return this builder instance
		 */
		public Builder maxRequestSize(int maxRequestSize) {
			this.maxRequestSize = maxRequestSize;
			return this;
		}

		/**
		 * Builds a new instance of {@link WebMvcStatelessServerTransport} with the
		 * configured settings.
		 * @return A new WebMvcStatelessServerTransport instance
		 * @throws IllegalStateException if required parameters are not set
		 */
		public WebMvcStatelessServerTransport build() {
			Assert.notNull(this.mcpEndpoint, "Message endpoint must be set");
			return new WebMvcStatelessServerTransport(
					this.jsonMapper == null ? McpJsonDefaults.getMapper() : this.jsonMapper, this.mcpEndpoint,
					this.contextExtractor, this.securityValidator, this.maxRequestSize);
		}

	}

}
