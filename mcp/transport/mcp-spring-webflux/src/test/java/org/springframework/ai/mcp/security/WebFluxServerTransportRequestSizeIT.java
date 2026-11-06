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

package org.springframework.ai.mcp.security;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublisher;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.util.stream.Stream;

import io.modelcontextprotocol.server.McpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.BeforeParameterizedClassInvocation;
import org.junit.jupiter.params.Parameter;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import reactor.netty.DisposableServer;
import reactor.netty.http.server.HttpServer;

import org.springframework.ai.mcp.server.webflux.transport.WebFluxSseServerTransportProvider;
import org.springframework.ai.mcp.server.webflux.transport.WebFluxStatelessServerTransport;
import org.springframework.ai.mcp.server.webflux.transport.WebFluxStreamableServerTransportProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.HttpHandler;
import org.springframework.http.server.reactive.ReactorHttpHandlerAdapter;
import org.springframework.web.reactive.function.server.HandlerStrategies;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Test the request body size limit of all transport types against a real server,
 * including chunked requests that carry no {@code Content-Length} header and can only be
 * bounded while the body is read. The limit is the codec {@code maxInMemorySize}, which
 * bounds how much of the body {@code bodyToMono(String.class)} buffers.
 * <p>
 * Oversized requests are answered with a 500 rather than a 413: functional endpoints do
 * not map the resulting {@code DataBufferLimitException} to a status (only annotated
 * controllers do), so it surfaces as a server error. The body is still rejected without
 * being buffered in full.
 *
 * @author Daniel Garnier-Moiroux
 */
@Timeout(30)
@ParameterizedClass
@MethodSource("transports")
public class WebFluxServerTransportRequestSizeIT {

	private static final int MAX_REQUEST_SIZE = 2048;

	private static final String MESSAGE_ENDPOINT = "/mcp/message";

	private static final String SSE_ENDPOINT = "/sse";

	// HTTP/1.1 so that bodies of unknown length are sent with chunked transfer encoding.
	private static final HttpClient httpClient = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

	@Parameter
	private static Transport transport;

	private static DisposableServer httpServer;

	private static String baseUrl;

	/**
	 * Lines of the SSE stream opened to obtain a session, for the SSE transport only.
	 */
	private Stream<String> sseStream;

	@BeforeParameterizedClassInvocation
	static void createTransportAndStartServer(Transport transport) {
		startServer(transport.routerFunction());
	}

	@AfterAll
	static void afterAll() {
		stopServer();
	}

	@AfterEach
	void tearDown() {
		if (this.sseStream != null) {
			this.sseStream.close();
		}
	}

	@Test
	void acceptsChunkedBodyWithinLimit() throws Exception {
		int status = post(chunked(initializeRequest("test-client")));

		assertThat(status).isEqualTo(HttpStatus.OK.value());
	}

	@Test
	void rejectsChunkedBodyAboveLimit() throws Exception {
		int status = post(chunked(initializeRequest("a".repeat(MAX_REQUEST_SIZE))));

		assertThat(status).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR.value());
	}

	@Test
	void rejectsContentLengthAboveLimit() throws Exception {
		int status = post(BodyPublishers.ofString(initializeRequest("a".repeat(MAX_REQUEST_SIZE))));

		assertThat(status).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR.value());
	}

	/**
	 * A body publisher with an unknown length, which makes the client send the body with
	 * chunked transfer encoding and no {@code Content-Length} header.
	 */
	private static BodyPublisher chunked(String body) {
		return BodyPublishers.fromPublisher(BodyPublishers.ofString(body, StandardCharsets.UTF_8));
	}

	/**
	 * A valid initialize request, whose size is controlled by the client name.
	 */
	private static String initializeRequest(String clientName) {
		return """
				{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-06-18",\
				"capabilities":{},"clientInfo":{"name":"%s","version":"1.0.0"}}}""".formatted(clientName);
	}

	private int post(BodyPublisher body) throws IOException, InterruptedException {
		HttpRequest request = HttpRequest.newBuilder(messageUri())
			.header("Content-Type", "application/json")
			.header("Accept", "application/json, text/event-stream")
			.POST(body)
			.build();
		return httpClient.send(request, BodyHandlers.discarding()).statusCode();
	}

	/**
	 * The URI to POST messages to. The SSE transport only accepts messages for an open
	 * session, so an SSE stream is opened and the message endpoint, which carries the
	 * session id, is read from its first event.
	 */
	private URI messageUri() throws IOException, InterruptedException {
		if (!(transport instanceof Sse)) {
			return URI.create(baseUrl + MESSAGE_ENDPOINT);
		}
		HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + SSE_ENDPOINT))
			.header("Accept", "text/event-stream")
			.GET()
			.build();
		this.sseStream = httpClient.send(request, BodyHandlers.ofLines()).body();
		String endpoint = this.sseStream.filter(line -> line.startsWith("data:"))
			.map(line -> line.substring("data:".length()).strip())
			.findFirst()
			.orElseThrow(() -> new IllegalStateException("No endpoint event received on the SSE stream"));
		return URI.create(baseUrl + endpoint);
	}

	// ----------------------------------------------------
	// Server management
	// ----------------------------------------------------

	private static void startServer(RouterFunction<?> routerFunction) {
		HandlerStrategies strategies = HandlerStrategies.builder()
			.codecs(configurer -> configurer.defaultCodecs().maxInMemorySize(MAX_REQUEST_SIZE))
			.build();
		HttpHandler httpHandler = RouterFunctions.toHttpHandler(routerFunction, strategies);
		ReactorHttpHandlerAdapter adapter = new ReactorHttpHandlerAdapter(httpHandler);
		httpServer = HttpServer.create().port(0).handle(adapter).bindNow();
		baseUrl = "http://localhost:" + httpServer.port();
	}

	private static void stopServer() {
		if (httpServer != null) {
			httpServer.disposeNow();
		}
	}

	// ----------------------------------------------------
	// Transport servers to test
	// ----------------------------------------------------

	/**
	 * All transport types we want to test. We use a {@link MethodSource} rather than a
	 * {@link org.junit.jupiter.params.provider.ValueSource} to provide a readable name.
	 */
	static Stream<Arguments> transports() {
		//@formatter:off
		return Stream.of(
				Arguments.of(Named.named("SSE", new Sse())),
				Arguments.of(Named.named("Streamable HTTP", new StreamableHttp())),
				Arguments.of(Named.named("Stateless", new Stateless()))
		);
		//@formatter:on
	}

	/**
	 * Represents a server transport we want to test.
	 */
	interface Transport {

		RouterFunction<?> routerFunction();

	}

	static class Sse implements Transport {

		private final WebFluxSseServerTransportProvider transportProvider;

		Sse() {
			this.transportProvider = WebFluxSseServerTransportProvider.builder()
				.sseEndpoint(SSE_ENDPOINT)
				.messageEndpoint(MESSAGE_ENDPOINT)
				.build();
			McpServer.sync(this.transportProvider).serverInfo("test-server", "1.0.0").build();
		}

		@Override
		public RouterFunction<?> routerFunction() {
			return this.transportProvider.getRouterFunction();
		}

	}

	static class StreamableHttp implements Transport {

		private final WebFluxStreamableServerTransportProvider transportProvider;

		StreamableHttp() {
			this.transportProvider = WebFluxStreamableServerTransportProvider.builder()
				.messageEndpoint(MESSAGE_ENDPOINT)
				.build();
			McpServer.sync(this.transportProvider).serverInfo("test-server", "1.0.0").build();
		}

		@Override
		public RouterFunction<?> routerFunction() {
			return this.transportProvider.getRouterFunction();
		}

	}

	static class Stateless implements Transport {

		private final WebFluxStatelessServerTransport transportProvider;

		Stateless() {
			this.transportProvider = WebFluxStatelessServerTransport.builder()
				.messageEndpoint(MESSAGE_ENDPOINT)
				.build();
			McpServer.sync(this.transportProvider).serverInfo("test-server", "1.0.0").build();
		}

		@Override
		public RouterFunction<?> routerFunction() {
			return this.transportProvider.getRouterFunction();
		}

	}

}
