/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.testcontainers.service.connection.docker;

import org.junit.jupiter.api.Test;
import org.testcontainers.containers.DockerMcpGatewayContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import org.springframework.ai.mcp.client.common.autoconfigure.McpSseClientConnectionDetails;
import org.springframework.ai.mcp.client.common.autoconfigure.properties.McpSseClientProperties;
import org.springframework.ai.mcp.client.httpclient.autoconfigure.SseHttpClientTransportAutoConfiguration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import static org.assertj.core.api.Assertions.assertThat;

@SpringJUnitConfig
@Testcontainers
class DockerMcpGatewayContainerConnectionDetailsFactoryIT {

	@Container
	@ServiceConnection
	private static final DockerMcpGatewayContainer MCP_GATEWAY = new DockerMcpGatewayContainer("docker/mcp-gateway:v2");

	@Autowired
	private McpSseClientConnectionDetails connectionDetails;

	@Test
	void test() {
		assertThat(this.connectionDetails.getConnections()).containsEntry("gateway",
				new McpSseClientProperties.SseParameters(MCP_GATEWAY.getEndpoint(), "/sse"));
	}

	@Configuration(proxyBeanMethods = false)
	@ImportAutoConfiguration(SseHttpClientTransportAutoConfiguration.class)
	static class Config {

	}

}
