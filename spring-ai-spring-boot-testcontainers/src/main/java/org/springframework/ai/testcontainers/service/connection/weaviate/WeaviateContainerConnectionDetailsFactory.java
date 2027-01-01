/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.testcontainers.service.connection.weaviate;

import org.testcontainers.weaviate.WeaviateContainer;

import org.springframework.ai.vectorstore.weaviate.autoconfigure.WeaviateConnectionDetails;
import org.springframework.boot.testcontainers.service.connection.ContainerConnectionDetailsFactory;
import org.springframework.boot.testcontainers.service.connection.ContainerConnectionSource;

/**
 * @author Eddú Meléndez
 */
class WeaviateContainerConnectionDetailsFactory
		extends ContainerConnectionDetailsFactory<WeaviateContainer, WeaviateConnectionDetails> {

	@Override
	public WeaviateConnectionDetails getContainerConnectionDetails(
			ContainerConnectionSource<WeaviateContainer> source) {
		return new WeaviateContainerConnectionDetails(source);
	}

	/**
	 * {@link WeaviateConnectionDetails} backed by a {@link ContainerConnectionSource}.
	 */
	private static final class WeaviateContainerConnectionDetails extends ContainerConnectionDetails<WeaviateContainer>
			implements WeaviateConnectionDetails {

		private WeaviateContainerConnectionDetails(ContainerConnectionSource<WeaviateContainer> source) {
			super(source);
		}

		@Override
		public String getHost() {
			return getContainer().getHttpHostAddress();
		}

		@Override
		public String getGrpcHost() {
			return getContainer().getGrpcHostAddress();
		}

	}

}
