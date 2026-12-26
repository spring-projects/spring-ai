/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.testcontainers.service.connection.opensearch;

import org.jspecify.annotations.Nullable;
import org.testcontainers.containers.localstack.LocalStackContainer;

import org.springframework.ai.vectorstore.opensearch.autoconfigure.AwsOpenSearchConnectionDetails;
import org.springframework.boot.testcontainers.service.connection.ContainerConnectionDetailsFactory;
import org.springframework.boot.testcontainers.service.connection.ContainerConnectionSource;
import org.springframework.util.Assert;

/**
 * @author Eddú Meléndez
 */
class AwsOpenSearchContainerConnectionDetailsFactory
		extends ContainerConnectionDetailsFactory<LocalStackContainer, AwsOpenSearchConnectionDetails> {

	@Override
	public AwsOpenSearchConnectionDetails getContainerConnectionDetails(
			ContainerConnectionSource<LocalStackContainer> source) {
		return new AwsOpenSearchContainerConnectionDetails(source);
	}

	/**
	 * {@link AwsOpenSearchConnectionDetails} backed by a
	 * {@link ContainerConnectionSource}.
	 */
	private static final class AwsOpenSearchContainerConnectionDetails
			extends ContainerConnectionDetails<LocalStackContainer> implements AwsOpenSearchConnectionDetails {

		private AwsOpenSearchContainerConnectionDetails(ContainerConnectionSource<LocalStackContainer> source) {
			super(source);
		}

		@Override
		public String getRegion() {
			return getContainer().getRegion();
		}

		@Override
		public String getAccessKey() {
			return getContainer().getAccessKey();
		}

		@Override
		public String getSecretKey() {
			return getContainer().getSecretKey();
		}

		@Override
		public String getHost(@Nullable String domainName) {
			Assert.notNull(domainName, "expected non null domainName");
			return "%s.%s.opensearch.localhost.localstack.cloud:%s".formatted(domainName, getContainer().getRegion(),
					getContainer().getMappedPort(4566));
		}

	}

}
