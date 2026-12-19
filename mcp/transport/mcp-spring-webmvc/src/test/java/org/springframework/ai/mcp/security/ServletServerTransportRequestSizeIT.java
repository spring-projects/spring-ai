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
import io.modelcontextprotocol.server.McpStatelessSyncServer;
import io.modelcontextprotocol.server.McpSyncServer;
import org.apache.catalina.LifecycleException;
import org.apache.catalina.LifecycleState;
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

import org.springframework.ai.mcp.server.TomcatTestUtil;
import org.springframework.ai.mcp.server.TomcatTestUtil.TomcatServer;
import org.springframework.ai.mcp.server.webmvc.transport.WebMvcSseServerTransportProvider;
import org.springframework.ai.mcp.server.webmvc.transport.WebMvcStatelessServerTransport;
import org.springframework.ai.mcp.server.webmvc.transport.WebMvcStreamableServerTransportProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.ServerResponse;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Test the request body size limit of all transport types against a real servlet
 * container, including chunked requests that carry no {@code Content-Length} header and
 * can only be bounded while the body is read.
 *
 * @author Daniel Garnier-Moiroux
 */
@Timeout(30)
@ParameterizedClass
@MethodSource("transports")
public class ServletServerTransportRequestSizeIT {

	private static final int MAX_REQUEST_SIZE = 2048;

	private static final String MESSAGE_ENDPOINT = "/mcp/message";

	private static final String SSE_ENDPOINT = "/sse";

	// HTTP/1.1 so that bodies of unknown length are sent with chunked transfer encoding.
	private static final HttpClient httpClient = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

	@Parameter
	private static Class<?> configClass;

	private static TomcatServer tomcatServer;

	private static String baseUrl;

	/**
	 * Lines of the SSE stream opened to obtain a session, for the SSE transport only.
	 */
	private Stream<String> sseStream;

	@BeforeParameterizedClassInvocation
	static void createTransportAndStartTomcat(Class<?> configClass) {
		startTomcat(configClass);
	}

	@AfterAll
	static void afterAll() {
		stopTomcat();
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

		assertThat(status).isEqualTo(HttpStatus.CONTENT_TOO_LARGE.value());
	}

	@Test
	void rejectsContentLengthAboveLimit() throws Exception {
		int status = post(BodyPublishers.ofString(initializeRequest("a".repeat(MAX_REQUEST_SIZE))));

		assertThat(status).isEqualTo(HttpStatus.CONTENT_TOO_LARGE.value());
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
		if (configClass != SseConfig.class) {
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
	// Tomcat management
	// ----------------------------------------------------

	private static void startTomcat(Class<?> componentClass) {
		tomcatServer = TomcatTestUtil.createTomcatServer("", 0, componentClass);
		try {
			tomcatServer.tomcat().start();
			assertThat(tomcatServer.tomcat().getServer().getState()).isEqualTo(LifecycleState.STARTED);
		}
		catch (Exception e) {
			throw new RuntimeException("Failed to start Tomcat", e);
		}
		baseUrl = "http://localhost:" + tomcatServer.tomcat().getConnector().getLocalPort();
	}

	private static void stopTomcat() {
		if (tomcatServer != null) {
			if (tomcatServer.appContext() != null) {
				tomcatServer.appContext().close();
			}
			if (tomcatServer.tomcat() != null) {
				try {
					tomcatServer.tomcat().stop();
					tomcatServer.tomcat().destroy();
				}
				catch (LifecycleException e) {
					throw new RuntimeException("Failed to stop Tomcat", e);
				}
			}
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
				Arguments.arguments(Named.named("SSE", SseConfig.class)),
				Arguments.arguments(Named.named("Streamable HTTP", StreamableHttpConfig.class)),
				Arguments.arguments(Named.named("Stateless", StatelessConfig.class))
		);
		//@formatter:on
	}

	// ----------------------------------------------------
	// Spring Configuration classes
	// ----------------------------------------------------

	@Configuration
	@EnableWebMvc
	static class SseConfig {

		@Bean
		public WebMvcSseServerTransportProvider webMvcSseServerTransport() {
			return WebMvcSseServerTransportProvider.builder()
				.sseEndpoint(SSE_ENDPOINT)
				.messageEndpoint(MESSAGE_ENDPOINT)
				.maxRequestSize(MAX_REQUEST_SIZE)
				.build();
		}

		@Bean
		public RouterFunction<ServerResponse> routerFunction(WebMvcSseServerTransportProvider transportProvider) {
			return transportProvider.getRouterFunction();
		}

		@Bean
		public McpSyncServer mcpServer(WebMvcSseServerTransportProvider transportProvider) {
			return McpServer.sync(transportProvider).serverInfo("test-server", "1.0.0").build();
		}

	}

	@Configuration
	@EnableWebMvc
	static class StreamableHttpConfig {

		@Bean
		public WebMvcStreamableServerTransportProvider webMvcStreamableServerTransport() {
			return WebMvcStreamableServerTransportProvider.builder()
				.mcpEndpoint(MESSAGE_ENDPOINT)
				.maxRequestSize(MAX_REQUEST_SIZE)
				.build();
		}

		@Bean
		public RouterFunction<ServerResponse> routerFunction(
				WebMvcStreamableServerTransportProvider transportProvider) {
			return transportProvider.getRouterFunction();
		}

		@Bean
		public McpSyncServer mcpServer(WebMvcStreamableServerTransportProvider transportProvider) {
			return McpServer.sync(transportProvider).serverInfo("test-server", "1.0.0").build();
		}

	}

	@Configuration
	@EnableWebMvc
	static class StatelessConfig {

		@Bean
		public WebMvcStatelessServerTransport webMvcStatelessServerTransport() {
			return WebMvcStatelessServerTransport.builder()
				.messageEndpoint(MESSAGE_ENDPOINT)
				.maxRequestSize(MAX_REQUEST_SIZE)
				.build();
		}

		@Bean
		public RouterFunction<ServerResponse> routerFunction(WebMvcStatelessServerTransport transportProvider) {
			return transportProvider.getRouterFunction();
		}

		@Bean
		public McpStatelessSyncServer mcpStatelessServer(WebMvcStatelessServerTransport transportProvider) {
			return McpServer.sync(transportProvider).serverInfo("test-server", "1.0.0").build();
		}

	}

}
