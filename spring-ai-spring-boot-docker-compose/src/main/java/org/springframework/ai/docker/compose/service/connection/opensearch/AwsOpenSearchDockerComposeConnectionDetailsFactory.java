/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.docker.compose.service.connection.opensearch;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.vectorstore.opensearch.autoconfigure.AwsOpenSearchConnectionDetails;
import org.springframework.ai.vectorstore.opensearch.autoconfigure.OpenSearchConnectionDetails;
import org.springframework.boot.docker.compose.core.RunningService;
import org.springframework.boot.docker.compose.service.connection.DockerComposeConnectionDetailsFactory;
import org.springframework.boot.docker.compose.service.connection.DockerComposeConnectionSource;
import org.springframework.util.Assert;

/**
 * @author Eddú Meléndez
 */
class AwsOpenSearchDockerComposeConnectionDetailsFactory
		extends DockerComposeConnectionDetailsFactory<AwsOpenSearchConnectionDetails> {

	private static final int LOCALSTACK_PORT = 4566;

	protected AwsOpenSearchDockerComposeConnectionDetailsFactory() {
		super("localstack/localstack");
	}

	@Override
	protected AwsOpenSearchConnectionDetails getDockerComposeConnectionDetails(DockerComposeConnectionSource source) {
		return new AwsOpenSearchDockerComposeConnectionDetails(source.getRunningService());
	}

	/**
	 * {@link OpenSearchConnectionDetails} backed by a {@code OpenSearch}
	 * {@link RunningService}.
	 */
	static class AwsOpenSearchDockerComposeConnectionDetails extends DockerComposeConnectionDetails
			implements AwsOpenSearchConnectionDetails {

		private final AwsOpenSearchEnvironment environment;

		private final int port;

		AwsOpenSearchDockerComposeConnectionDetails(RunningService service) {
			super(service);
			this.environment = new AwsOpenSearchEnvironment(service.env());
			this.port = service.ports().get(LOCALSTACK_PORT);
		}

		@Override
		public String getRegion() {
			return this.environment.getRegion();
		}

		@Override
		public String getAccessKey() {
			return this.environment.getAccessKey();
		}

		@Override
		public String getSecretKey() {
			return this.environment.getSecretKey();
		}

		@Override
		public String getHost(@Nullable String domainName) {
			Assert.notNull(domainName, "expected non-null domain name");
			return "%s.%s.opensearch.localhost.localstack.cloud:%s".formatted(domainName, this.environment.getRegion(),
					this.port);
		}

	}

}
