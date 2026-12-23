/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.docker.compose.service.connection.docker;

import org.junit.jupiter.api.Test;
import org.testcontainers.utility.DockerImageName;

import org.springframework.ai.mcp.client.common.autoconfigure.McpSseClientConnectionDetails;
import org.springframework.boot.docker.compose.service.connection.test.AbstractDockerComposeIT;

import static org.assertj.core.api.Assertions.assertThat;

class DockerMcpGatewayDockerComposeConnectionDetailsFactoryIT extends AbstractDockerComposeIT {

	protected DockerMcpGatewayDockerComposeConnectionDetailsFactoryIT() {
		super("docker-agents-gateway-compose.yaml", DockerImageName.parse("docker/mcp-gateway"));
	}

	@Test
	void runCreatesConnectionDetails() {
		McpSseClientConnectionDetails connectionDetails = run(McpSseClientConnectionDetails.class);
		assertThat(connectionDetails.getConnections()).hasSize(1);
		assertThat(connectionDetails.getConnections().get("gateway").url()).startsWith("http://");
		assertThat(connectionDetails.getConnections().get("gateway").sseEndpoint()).contains("/sse");
	}

}
