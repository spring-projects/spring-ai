/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.docker.compose.service.connection.milvus;

import org.springframework.ai.vectorstore.milvus.autoconfigure.MilvusServiceClientConnectionDetails;
import org.springframework.boot.docker.compose.core.RunningService;
import org.springframework.boot.docker.compose.service.connection.DockerComposeConnectionDetailsFactory;
import org.springframework.boot.docker.compose.service.connection.DockerComposeConnectionSource;

/**
 * @author Eddú Meléndez
 */
class MilvusDockerComposeConnectionDetailsFactory
		extends DockerComposeConnectionDetailsFactory<MilvusServiceClientConnectionDetails> {

	private static final int MILVUS_GRPC_PORT = 19530;

	protected MilvusDockerComposeConnectionDetailsFactory() {
		super("milvusdb/milvus");
	}

	@Override
	protected MilvusServiceClientConnectionDetails getDockerComposeConnectionDetails(
			DockerComposeConnectionSource source) {
		return new MilvusDockerComposeConnectionDetails(source.getRunningService());
	}

	/**
	 * {@link MilvusServiceClientConnectionDetails} backed by a {@code Milvus}
	 * {@link RunningService}.
	 */
	static class MilvusDockerComposeConnectionDetails extends DockerComposeConnectionDetails
			implements MilvusServiceClientConnectionDetails {

		private final String host;

		private final int port;

		MilvusDockerComposeConnectionDetails(RunningService service) {
			super(service);
			this.host = service.host();
			this.port = service.ports().get(MILVUS_GRPC_PORT);
		}

		@Override
		public String getHost() {
			return this.host;
		}

		@Override
		public int getPort() {
			return this.port;
		}

	}

}
