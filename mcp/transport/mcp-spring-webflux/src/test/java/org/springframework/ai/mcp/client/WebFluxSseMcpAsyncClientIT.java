/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.client;

import java.time.Duration;

import io.modelcontextprotocol.client.AbstractMcpAsyncClientTests;
import io.modelcontextprotocol.client.McpAsyncClient;
import io.modelcontextprotocol.spec.McpClientTransport;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.junit.jupiter.api.Timeout;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import org.springframework.ai.mcp.client.webflux.transport.WebFluxSseClientTransport;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Tests for the {@link McpAsyncClient} with {@link WebFluxSseClientTransport}.
 *
 * @author Christian Tzolov
 */
@Testcontainers
@Timeout(60)
class WebFluxSseMcpAsyncClientIT extends AbstractMcpAsyncClientTests {

	private static final Log logger = LogFactory.getLog(WebFluxSseMcpAsyncClientIT.class);

	@Container
	@SuppressWarnings("resource")
	static GenericContainer<?> container = new GenericContainer<>("docker.io/node:lts-alpine3.23")
		.withCommand("npx -y @modelcontextprotocol/server-everything@2025.12.18 sse")
		.withLogConsumer(outputFrame -> logger.info(outputFrame.getUtf8String()))
		.withExposedPorts(3001)
		.waitingFor(Wait.forHttp("/").forStatusCode(404).forPort(3001));

	@Override
	protected McpClientTransport createMcpTransport() {
		String host = "http://" + container.getHost() + ":" + container.getMappedPort(3001);
		return WebFluxSseClientTransport.builder(WebClient.builder().baseUrl(host)).build();
	}

	protected Duration getInitializationTimeout() {
		return Duration.ofSeconds(10);
	}

}
