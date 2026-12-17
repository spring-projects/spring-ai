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

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.json.TypeRef;
import io.modelcontextprotocol.server.McpTransportContextExtractor;
import io.modelcontextprotocol.server.transport.ServerTransportSecurityException;
import io.modelcontextprotocol.server.transport.ServerTransportSecurityValidator;
import io.modelcontextprotocol.spec.HttpHeaders;
import io.modelcontextprotocol.spec.McpError;
import io.modelcontextprotocol.spec.McpSchema;
import io.modelcontextprotocol.spec.McpStreamableServerSession;
import io.modelcontextprotocol.spec.McpStreamableServerTransport;
import io.modelcontextprotocol.spec.McpStreamableServerTransportProvider;
import io.modelcontextprotocol.spec.ProtocolVersions;
import io.modelcontextprotocol.util.Assert;
import io.modelcontextprotocol.util.KeepAliveScheduler;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.jspecify.annotations.Nullable;
import reactor.core.Disposable;
import reactor.core.Exceptions;
import reactor.core.publisher.Flux;
import reactor.core.publisher.FluxSink;
import reactor.core.publisher.Mono;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;

/**
 * Implementation of a WebFlux based {@link McpStreamableServerTransportProvider}.
 *
 * @author Dariusz Jędrzejczyk
 * @author Christian Tzolov
 * @author Dimitar Proynov
 */
public final class WebFluxStreamableServerTransportProvider implements McpStreamableServerTransportProvider {

	private static final Log logger = LogFactory.getLog(WebFluxStreamableServerTransportProvider.class);

	public static final String MESSAGE_EVENT_TYPE = "message";

	private final McpJsonMapper jsonMapper;

	private final String mcpEndpoint;

	private final boolean disallowDelete;

	private final RouterFunction<?> routerFunction;

	private McpStreamableServerSession.@Nullable Factory sessionFactory;

	private final ConcurrentHashMap<String, McpStreamableServerSession> sessions = new ConcurrentHashMap<>();

	private McpTransportContextExtractor<ServerRequest> contextExtractor;

	private volatile boolean isClosing = false;

	private @Nullable KeepAliveScheduler keepAliveScheduler;

	/**
	 * Duration of inactivity after which an idle session is evicted. If {@code null},
	 * idle sessions are never evicted.
	 */
	private final @Nullable Duration sessionIdleTimeout;

	/**
	 * Tracks the last access time per session id, used to evict idle sessions.
	 */
	private final ConcurrentHashMap<String, Instant> sessionLastAccessTimes = new ConcurrentHashMap<>();

	private @Nullable Disposable idleSessionScheduler;

	/**
	 * Max number of session this provider supports before discarding new initialization
	 * requests.
	 */
	private final long maxSessions;

	/**
	 * Security validator for validating HTTP requests.
	 */
	private final ServerTransportSecurityValidator securityValidator;

	private WebFluxStreamableServerTransportProvider(McpJsonMapper jsonMapper, String mcpEndpoint,
			McpTransportContextExtractor<ServerRequest> contextExtractor, boolean disallowDelete,
			@Nullable Duration keepAliveInterval, @Nullable Duration sessionIdleTimeout,
			ServerTransportSecurityValidator securityValidator, long maxSessions) {
		Assert.notNull(jsonMapper, "JsonMapper must not be null");
		Assert.notNull(mcpEndpoint, "Message endpoint must not be null");
		Assert.notNull(contextExtractor, "Context extractor must not be null");
		Assert.notNull(securityValidator, "Security validator must not be null");

		this.jsonMapper = jsonMapper;
		this.mcpEndpoint = mcpEndpoint;
		this.contextExtractor = contextExtractor;
		this.disallowDelete = disallowDelete;
		this.securityValidator = securityValidator;
		this.maxSessions = maxSessions;
		this.sessionIdleTimeout = sessionIdleTimeout;
		this.routerFunction = RouterFunctions.route()
			.GET(this.mcpEndpoint, this::handleGet)
			.POST(this.mcpEndpoint, this::handlePost)
			.DELETE(this.mcpEndpoint, this::handleDelete)
			.build();

		if (keepAliveInterval != null) {
			this.keepAliveScheduler = KeepAliveScheduler
				.builder(() -> (this.isClosing) ? Flux.empty() : Flux.fromIterable(this.sessions.values()))
				.initialDelay(keepAliveInterval)
				.interval(keepAliveInterval)
				.build();

			this.keepAliveScheduler.start();
		}

		if (sessionIdleTimeout != null) {
			this.idleSessionScheduler = Flux.interval(sessionIdleTimeout, sessionIdleTimeout)
				.subscribe(tick -> this.evictIdleSessions());
		}
	}

	@Override
	public List<String> protocolVersions() {
		return List.of(ProtocolVersions.MCP_2024_11_05, ProtocolVersions.MCP_2025_03_26,
				ProtocolVersions.MCP_2025_06_18, ProtocolVersions.MCP_2025_11_25);
	}

	@Override
	public void setSessionFactory(McpStreamableServerSession.Factory sessionFactory) {
		this.sessionFactory = sessionFactory;
	}

	@Override
	public Mono<Void> notifyClients(String method, Object params) {
		if (this.sessions.isEmpty()) {
			logger.debug("No active sessions to broadcast message to");
			return Mono.empty();
		}

		if (logger.isDebugEnabled()) {
			logger.debug("Attempting to broadcast message to " + this.sessions.size() + " active sessions");
		}

		return Flux.fromIterable(this.sessions.values())
			.flatMap(session -> session.sendNotification(method, params).doOnError(e -> {
				if (logger.isErrorEnabled()) {
					logger.error("Failed to send message to session " + session.getId() + ": " + e.getMessage());
				}
			}).onErrorComplete())
			.then();
	}

	@Override
	public Mono<Void> notifyClient(String sessionId, String method, Object params) {
		return Mono.defer(() -> {
			McpStreamableServerSession session = this.sessions.get(sessionId);
			if (session == null) {
				if (logger.isDebugEnabled()) {
					logger.debug("Session " + sessionId + " not found");
				}
				return Mono.empty();
			}
			return session.sendNotification(method, params);
		});
	}

	@Override
	public Mono<Void> closeGracefully() {
		return Mono.defer(() -> {
			this.isClosing = true;
			return Flux.fromIterable(this.sessions.values()).doFirst(() -> {
				if (logger.isDebugEnabled()) {
					logger.debug("Initiating graceful shutdown with " + this.sessions.size() + " active sessions");
				}
			}).flatMap(McpStreamableServerSession::closeGracefully).then();
		}).then().doOnSuccess(v -> {
			this.sessions.clear();
			this.sessionLastAccessTimes.clear();
			if (this.keepAliveScheduler != null) {
				this.keepAliveScheduler.shutdown();
			}
			if (this.idleSessionScheduler != null) {
				this.idleSessionScheduler.dispose();
			}
		});
	}

	/**
	 * Returns the WebFlux router function that defines the transport's HTTP endpoints.
	 * This router function should be integrated into the application's web configuration.
	 *
	 * <p>
	 * The router function defines one endpoint with three methods:
	 * <ul>
	 * <li>GET {messageEndpoint} - For the client listening SSE stream</li>
	 * <li>POST {messageEndpoint} - For receiving client messages</li>
	 * <li>DELETE {messageEndpoint} - For removing sessions</li>
	 * </ul>
	 * @return The configured {@link RouterFunction} for handling HTTP requests
	 */
	public RouterFunction<?> getRouterFunction() {
		return this.routerFunction;
	}

	/**
	 * Opens the listening SSE streams for clients.
	 * @param request The incoming server request
	 * @return A Mono which emits a response with the SSE event stream
	 */
	private Mono<ServerResponse> handleGet(ServerRequest request) {
		if (this.isClosing) {
			return ServerResponse.status(HttpStatus.SERVICE_UNAVAILABLE).bodyValue("Server is shutting down");
		}

		try {
			var headers = HeaderUtils.collectHeaders(request);
			this.securityValidator.validateHeaders(headers);
		}
		catch (ServerTransportSecurityException e) {
			String errorMessage = e.getMessage();
			return ServerResponse.status(e.getStatusCode()).bodyValue(errorMessage != null ? errorMessage : "");
		}

		McpTransportContext transportContext = this.contextExtractor.extract(request);

		return Mono.defer(() -> {
			List<MediaType> acceptHeaders = request.headers().asHttpHeaders().getAccept();
			if (!acceptHeaders.contains(MediaType.TEXT_EVENT_STREAM)) {
				return ServerResponse.badRequest().bodyValue("Invalid Accept header. Expected TEXT_EVENT_STREAM");
			}

			if (!hasMcpSessionIdHeader(request)) {
				return ServerResponse.badRequest().bodyValue("Session ID required in mcp-session-id header");
			}

			String sessionId = request.headers().asHttpHeaders().getFirst(HttpHeaders.MCP_SESSION_ID);

			McpStreamableServerSession session = this.sessions.get(sessionId);

			if (sessionId == null || session == null) {
				return ServerResponse.notFound().build();
			}

			touchSession(sessionId);

			if (!request.headers().header(HttpHeaders.LAST_EVENT_ID).isEmpty()) {
				String lastId = request.headers().asHttpHeaders().getFirst(HttpHeaders.LAST_EVENT_ID);
				return ServerResponse.ok()
					.contentType(MediaType.TEXT_EVENT_STREAM)
					.body(session.replay(lastId)
						.contextWrite(ctx -> ctx.put(McpTransportContext.KEY, transportContext)),
							ServerSentEvent.class);
			}

			return ServerResponse.ok()
				.contentType(MediaType.TEXT_EVENT_STREAM)
				.body(Flux.<ServerSentEvent<?>>create(sink -> {
					WebFluxStreamableMcpSessionTransport sessionTransport = new WebFluxStreamableMcpSessionTransport(
							sink);
					McpStreamableServerSession.McpStreamableServerSessionStream listeningStream = session
						.listeningStream(sessionTransport);
					sink.onDispose(listeningStream::close);
					// TODO Clarify why the outer context is not present in the
					// Flux.create sink?
				}).contextWrite(ctx -> ctx.put(McpTransportContext.KEY, transportContext)), ServerSentEvent.class);

		}).contextWrite(ctx -> ctx.put(McpTransportContext.KEY, transportContext));
	}

	/**
	 * Handles incoming JSON-RPC messages from clients.
	 * @param request The incoming server request containing the JSON-RPC message
	 * @return A Mono with the response appropriate to a particular Streamable HTTP flow.
	 */
	private Mono<ServerResponse> handlePost(ServerRequest request) {
		if (this.isClosing) {
			return ServerResponse.status(HttpStatus.SERVICE_UNAVAILABLE).bodyValue("Server is shutting down");
		}

		try {
			var headers = HeaderUtils.collectHeaders(request);
			this.securityValidator.validateHeaders(headers);
		}
		catch (ServerTransportSecurityException e) {
			String errorMessage = e.getMessage();
			return ServerResponse.status(e.getStatusCode()).bodyValue(errorMessage != null ? errorMessage : "");
		}

		McpTransportContext transportContext = this.contextExtractor.extract(request);

		List<MediaType> acceptHeaders = request.headers().asHttpHeaders().getAccept();
		if (!(acceptHeaders.contains(MediaType.APPLICATION_JSON)
				&& acceptHeaders.contains(MediaType.TEXT_EVENT_STREAM))) {
			return ServerResponse.badRequest()
				.bodyValue("Invalid Accept headers. Expected TEXT_EVENT_STREAM and APPLICATION_JSON");
		}

		return request.bodyToMono(String.class).<ServerResponse>flatMap(body -> {
			try {
				McpSchema.JSONRPCMessage message = McpSchema.deserializeJsonRpcMessage(this.jsonMapper, body);
				if (message instanceof McpSchema.JSONRPCRequest jsonrpcRequest
						&& jsonrpcRequest.method().equals(McpSchema.METHOD_INITIALIZE)) {
					return handleInitRequest(jsonrpcRequest, hasMcpSessionIdHeader(request));
				}
				if (!hasMcpSessionIdHeader(request)) {
					return ServerResponse.badRequest()
						.bodyValue(McpError.builder(McpSchema.ErrorCodes.METHOD_NOT_FOUND)
							.message("Session ID missing")
							.build());
				}

				String sessionId = request.headers().asHttpHeaders().getFirst(HttpHeaders.MCP_SESSION_ID);
				McpStreamableServerSession session = this.sessions.get(sessionId);

				if (session == null || sessionId == null) {
					return ServerResponse.status(HttpStatus.NOT_FOUND)
						.bodyValue(McpError.builder(McpSchema.ErrorCodes.INTERNAL_ERROR)
							.message("Session not found: " + sessionId)
							.build());
				}

				touchSession(sessionId);

				if (message instanceof McpSchema.JSONRPCResponse jsonrpcResponse) {
					return session.accept(jsonrpcResponse).then(ServerResponse.accepted().build());
				}
				else if (message instanceof McpSchema.JSONRPCNotification jsonrpcNotification) {
					return session.accept(jsonrpcNotification).then(ServerResponse.accepted().build());
				}
				else if (message instanceof McpSchema.JSONRPCRequest jsonrpcRequest) {
					return ServerResponse.ok()
						.contentType(MediaType.TEXT_EVENT_STREAM)
						.body(Flux.<ServerSentEvent<?>>create(sink -> {
							WebFluxStreamableMcpSessionTransport st = new WebFluxStreamableMcpSessionTransport(sink);
							Mono<Void> stream = session.responseStream(jsonrpcRequest, st);
							Disposable streamSubscription = stream.onErrorComplete(err -> {
								sink.error(err);
								return true;
							}).contextWrite(sink.contextView()).subscribe();
							sink.onCancel(streamSubscription);
							// TODO Clarify why the outer context is not present in the
							// Flux.create sink?
						}).contextWrite(ctx -> ctx.put(McpTransportContext.KEY, transportContext)),
								ServerSentEvent.class);
				}
				else {
					return ServerResponse.badRequest()
						.bodyValue(McpError.builder(McpSchema.ErrorCodes.INVALID_REQUEST)
							.message("Unknown message type")
							.build());
				}
			}
			catch (IllegalArgumentException | IOException e) {
				if (logger.isErrorEnabled()) {
					logger.error("Failed to deserialize message: " + e.getMessage());
				}
				return ServerResponse.badRequest()
					.bodyValue(McpError.builder(McpSchema.ErrorCodes.INVALID_REQUEST)
						.message("Invalid message format")
						.build());
			}
		})
			.switchIfEmpty(ServerResponse.badRequest().bodyValue("Invalid message format"))
			.contextWrite(ctx -> ctx.put(McpTransportContext.KEY, transportContext));
	}

	private Mono<ServerResponse> handleDelete(ServerRequest request) {
		if (this.isClosing) {
			return ServerResponse.status(HttpStatus.SERVICE_UNAVAILABLE).bodyValue("Server is shutting down");
		}

		try {
			var headers = HeaderUtils.collectHeaders(request);
			this.securityValidator.validateHeaders(headers);
		}
		catch (ServerTransportSecurityException e) {
			String errorMessage = e.getMessage();
			return ServerResponse.status(e.getStatusCode()).bodyValue(errorMessage != null ? errorMessage : "");
		}

		McpTransportContext transportContext = this.contextExtractor.extract(request);

		return Mono.defer(() -> {
			if (!hasMcpSessionIdHeader(request)) {
				return ServerResponse.badRequest().bodyValue("Session ID required in mcp-session-id header");
			}

			if (this.disallowDelete) {
				return ServerResponse.status(HttpStatus.METHOD_NOT_ALLOWED).build();
			}

			String sessionId = request.headers().asHttpHeaders().getFirst(HttpHeaders.MCP_SESSION_ID);

			McpStreamableServerSession session = this.sessions.get(sessionId);

			if (session == null) {
				return ServerResponse.notFound().build();
			}
			return session.delete().doOnSuccess(unused -> {
				if (sessionId != null) {
					removeSession(sessionId);
				}
			}).then(ServerResponse.ok().build());
		}).contextWrite(ctx -> ctx.put(McpTransportContext.KEY, transportContext));
	}

	private Mono<ServerResponse> handleInitRequest(final McpSchema.JSONRPCRequest jsonrpcRequest,
			final boolean hasMcpSessionIdHeader) {
		if (this.sessionFactory == null) {
			return ServerResponse.status(HttpStatus.INTERNAL_SERVER_ERROR)
				.bodyValue(McpError.builder(McpSchema.ErrorCodes.INTERNAL_ERROR)
					.message("Session factory not initialized")
					.build());
		}
		if (hasMcpSessionIdHeader) {
			return ServerResponse.status(HttpStatus.BAD_REQUEST)
				.bodyValue(McpError.builder(McpSchema.ErrorCodes.INTERNAL_ERROR)
					.message("Session already initialized")
					.build());
		}
		if (this.sessions.size() >= this.maxSessions) {
			return ServerResponse.status(HttpStatus.SERVICE_UNAVAILABLE)
				.bodyValue(McpError.builder(McpSchema.ErrorCodes.INTERNAL_ERROR)
					.message("Max number of sessions reached")
					.build());
		}
		var typeReference = new TypeRef<McpSchema.InitializeRequest>() {
		};
		McpSchema.InitializeRequest initializeRequest = this.jsonMapper.convertValue(jsonrpcRequest.params(),
				typeReference);
		McpStreamableServerSession.McpStreamableServerSessionInit init = this.sessionFactory
			.startSession(initializeRequest);
		this.sessions.put(init.session().getId(), init.session());
		if (this.sessionIdleTimeout != null) {
			this.sessionLastAccessTimes.put(init.session().getId(), Instant.now());
		}
		return init.initResult().map(initializeResult -> {
			McpSchema.JSONRPCResponse jsonrpcResponse = new McpSchema.JSONRPCResponse(McpSchema.JSONRPC_VERSION,
					jsonrpcRequest.id(), initializeResult, null);
			try {
				return this.jsonMapper.writeValueAsString(jsonrpcResponse);
			}
			catch (IOException e) {
				logger.warn("Failed to serialize initResponse", e);
				throw Exceptions.propagate(e);
			}
		})
			.flatMap(initResult -> ServerResponse.ok()
				.contentType(MediaType.APPLICATION_JSON)
				.header(HttpHeaders.MCP_SESSION_ID, init.session().getId())
				.bodyValue(initResult));
	}

	/**
	 * Records the current time as the last access time for the given session, so that an
	 * active session is not evicted as idle. No-op when idle eviction is disabled or the
	 * session is no longer tracked.
	 * @param sessionId the id of the session that was just accessed
	 */
	private void touchSession(String sessionId) {
		if (this.sessionIdleTimeout != null) {
			this.sessionLastAccessTimes.computeIfPresent(sessionId, (id, lastAccess) -> Instant.now());
		}
	}

	/**
	 * Evicts and closes sessions that have been idle for longer than the configured
	 * {@code sessionIdleTimeout}. This reclaims session slots held by clients that
	 * initialized a session but never interacted with it again, mitigating resource
	 * exhaustion from abandoned sessions.
	 */
	private void evictIdleSessions() {
		if (this.sessionIdleTimeout == null || this.isClosing) {
			return;
		}
		final Instant now = Instant.now();
		for (var entry : this.sessionLastAccessTimes.entrySet()) {
			if (Duration.between(entry.getValue(), now).compareTo(this.sessionIdleTimeout) > 0) {
				final String sessionId = entry.getKey();
				McpStreamableServerSession session = removeSession(sessionId);
				if (logger.isDebugEnabled()) {
					logger.debug("Evicting idle session: " + sessionId);
				}
				session.closeGracefully().onErrorComplete().subscribe();
			}
		}
	}

	/**
	 * Checks whether the given request carries an {@code Mcp-Session-Id} header.
	 * @param request the incoming server request
	 * @return {@code true} if the header is present, regardless of its value
	 */
	private static boolean hasMcpSessionIdHeader(ServerRequest request) {
		return !request.headers().header(HttpHeaders.MCP_SESSION_ID).isEmpty();
	}

	private McpStreamableServerSession removeSession(String sessionId) {
		this.sessionLastAccessTimes.remove(sessionId);
		return this.sessions.remove(sessionId);
	}

	public static Builder builder() {
		return new Builder();
	}

	private class WebFluxStreamableMcpSessionTransport implements McpStreamableServerTransport {

		private final FluxSink<ServerSentEvent<?>> sink;

		WebFluxStreamableMcpSessionTransport(FluxSink<ServerSentEvent<?>> sink) {
			this.sink = sink;
		}

		@Override
		public Mono<Void> sendMessage(McpSchema.JSONRPCMessage message) {
			return this.sendMessage(message, null);
		}

		@Override
		public Mono<Void> sendMessage(McpSchema.JSONRPCMessage message, @Nullable String messageId) {
			return Mono.fromSupplier(() -> {
				try {
					return jsonMapper.writeValueAsString(message);
				}
				catch (IOException e) {
					throw Exceptions.propagate(e);
				}
			}).doOnNext(jsonText -> {
				var sseBuilder = ServerSentEvent.builder();
				if (messageId != null) {
					sseBuilder.id(messageId);
				}
				ServerSentEvent<Object> event = sseBuilder.event(MESSAGE_EVENT_TYPE).data(jsonText).build();
				this.sink.next(event);
			}).doOnError(e -> {
				// TODO log with sessionid
				Throwable exception = Exceptions.unwrap(e);
				this.sink.error(exception);
			}).then();
		}

		@Override
		public <T> T unmarshalFrom(Object data, TypeRef<T> typeRef) {
			return jsonMapper.convertValue(data, typeRef);
		}

		@Override
		public Mono<Void> closeGracefully() {
			return Mono.fromRunnable(this.sink::complete);
		}

		@Override
		public void close() {
			this.sink.complete();
		}

	}

	/**
	 * Builder for creating instances of {@link WebFluxStreamableServerTransportProvider}.
	 * <p>
	 * This builder provides a fluent API for configuring and creating instances of
	 * WebFluxStreamableServerTransportProvider with custom settings.
	 */
	public final static class Builder {

		private McpJsonMapper jsonMapper = McpJsonDefaults.getMapper();

		private String mcpEndpoint = "/mcp";

		private McpTransportContextExtractor<ServerRequest> contextExtractor = serverRequest -> McpTransportContext.EMPTY;

		private boolean disallowDelete;

		private @Nullable Duration keepAliveInterval;

		private long maxSessions = 100_000L;

		private ServerTransportSecurityValidator securityValidator = ServerTransportSecurityValidator.NOOP;

		private @Nullable Duration sessionIdleTimeout;

		private Builder() {
			// used by a static method
		}

		/**
		 * Sets the {@link McpJsonMapper} to use for JSON serialization/deserialization of
		 * MCP messages.
		 * @param jsonMapper The {@link McpJsonMapper} instance. Must not be null.
		 * @return this builder instance
		 * @throws IllegalArgumentException if jsonMapper is null
		 */
		public Builder jsonMapper(McpJsonMapper jsonMapper) {
			Assert.notNull(jsonMapper, "McpJsonMapper must not be null");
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
			Assert.notNull(contextExtractor, "contextExtractor must not be null");
			this.contextExtractor = contextExtractor;
			return this;
		}

		/**
		 * Sets whether the session removal capability is disabled.
		 * @param disallowDelete if {@code true}, the DELETE endpoint will not be
		 * supported and sessions won't be deleted.
		 * @return this builder instance
		 */
		public Builder disallowDelete(boolean disallowDelete) {
			this.disallowDelete = disallowDelete;
			return this;
		}

		/**
		 * Sets the keep-alive interval for the server transport.
		 * @param keepAliveInterval The interval for sending keep-alive messages. If null,
		 * no keep-alive will be scheduled.
		 * @return this builder instance
		 */
		public Builder keepAliveInterval(@Nullable Duration keepAliveInterval) {
			this.keepAliveInterval = keepAliveInterval;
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
		 * Sets the maximum supported sessions for this provider. If not set defaults to
		 * 100_000.
		 * <p>
		 * Note that this default is higher than the one applied by the Spring AI MCP
		 * server starters (10,000). When the provider is built programmatically, consider
		 * setting a limit that fits the expected number of clients.
		 * @param maxSessions - maximum allowed sessions for this provider
		 * @return this builder instance
		 * @throws IllegalArgumentException if maximum sessions is not positive number
		 */
		public Builder maxSessions(long maxSessions) {
			Assert.isTrue(maxSessions >= 0, "Max sessions must be greater than 0");
			this.maxSessions = maxSessions;
			return this;
		}

		/**
		 * Sets the idle timeout after which sessions with no client activity are evicted
		 * and closed. Activity is any inbound request (GET, POST or DELETE) resolving to
		 * the session. This reclaims session slots held by clients that initialized a
		 * session but never interacted with it again, mitigating resource exhaustion from
		 * abandoned sessions.
		 * <p>
		 * Keep-alive and idle eviction are complementary and may be enabled together:
		 * keep-alive pings preserve connected clients (a ping response counts as
		 * activity), while idle eviction reclaims abandoned sessions. When both are set,
		 * {@code sessionIdleTimeout} must be greater than the keep-alive interval so that
		 * a connected client answering pings is not evicted before it can respond;
		 * otherwise {@link #build()} throws.
		 * <p>
		 * Idle eviction is disabled by default. Unlike the Spring AI MCP server starters,
		 * which default to 30 minutes, a provider built programmatically keeps sessions
		 * until the client sends a DELETE request, so abandoned sessions occupy slots
		 * until {@link #maxSessions(long)} is reached. Configure a timeout unless clients
		 * are trusted to terminate their sessions.
		 * @param sessionIdleTimeout the maximum idle duration before eviction, or null to
		 * disable idle eviction (the default)
		 * @return this builder instance
		 */
		public Builder sessionIdleTimeout(@Nullable Duration sessionIdleTimeout) {
			this.sessionIdleTimeout = sessionIdleTimeout;
			return this;
		}

		/**
		 * Builds a new instance of {@link WebFluxStreamableServerTransportProvider} with
		 * the configured settings.
		 * @return A new WebFluxStreamableServerTransportProvider instance
		 * @throws IllegalStateException if required parameters are not set
		 */
		public WebFluxStreamableServerTransportProvider build() {
			Assert.notNull(this.mcpEndpoint, "Message endpoint must be set");
			if (this.sessionIdleTimeout != null && this.keepAliveInterval != null) {
				Assert.isTrue(this.sessionIdleTimeout.compareTo(this.keepAliveInterval) > 0,
						"sessionIdleTimeout must be greater than keepAliveInterval, otherwise a connected client "
								+ "may be evicted before it can answer a keep-alive ping");
			}
			return new WebFluxStreamableServerTransportProvider(this.jsonMapper, this.mcpEndpoint,
					this.contextExtractor, this.disallowDelete, this.keepAliveInterval, this.sessionIdleTimeout,
					this.securityValidator, this.maxSessions);
		}

	}

}
