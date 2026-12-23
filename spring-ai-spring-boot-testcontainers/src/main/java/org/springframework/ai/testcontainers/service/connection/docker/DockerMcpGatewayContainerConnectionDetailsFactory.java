/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.testcontainers.service.connection.docker;

import java.util.Map;

import org.testcontainers.containers.DockerMcpGatewayContainer;

import org.springframework.ai.mcp.client.common.autoconfigure.McpSseClientConnectionDetails;
import org.springframework.ai.mcp.client.common.autoconfigure.properties.McpSseClientProperties;
import org.springframework.boot.testcontainers.service.connection.ContainerConnectionDetailsFactory;
import org.springframework.boot.testcontainers.service.connection.ContainerConnectionSource;

/**
 * @author Eddú Meléndez
 */
class DockerMcpGatewayContainerConnectionDetailsFactory
		extends ContainerConnectionDetailsFactory<DockerMcpGatewayContainer, McpSseClientConnectionDetails> {

	@Override
	public McpSseClientConnectionDetails getContainerConnectionDetails(
			ContainerConnectionSource<DockerMcpGatewayContainer> source) {
		return new DockerMcpGatewayContainerConnectionDetails(source);
	}

	/**
	 * {@link McpSseClientConnectionDetails} backed by a
	 * {@link ContainerConnectionSource}.
	 */
	private static final class DockerMcpGatewayContainerConnectionDetails
			extends ContainerConnectionDetails<DockerMcpGatewayContainer> implements McpSseClientConnectionDetails {

		private DockerMcpGatewayContainerConnectionDetails(
				ContainerConnectionSource<DockerMcpGatewayContainer> source) {
			super(source);
		}

		@Override
		public Map<String, McpSseClientProperties.SseParameters> getConnections() {
			return Map.of("gateway", new McpSseClientProperties.SseParameters(getContainer().getEndpoint(), "/sse"));
		}

	}

}
