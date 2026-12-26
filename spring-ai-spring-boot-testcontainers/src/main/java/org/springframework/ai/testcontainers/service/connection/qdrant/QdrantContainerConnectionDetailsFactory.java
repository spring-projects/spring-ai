/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.testcontainers.service.connection.qdrant;

import org.jspecify.annotations.Nullable;
import org.testcontainers.qdrant.QdrantContainer;

import org.springframework.ai.vectorstore.qdrant.autoconfigure.QdrantConnectionDetails;
import org.springframework.boot.testcontainers.service.connection.ContainerConnectionDetailsFactory;
import org.springframework.boot.testcontainers.service.connection.ContainerConnectionSource;

/**
 * @author Eddú Meléndez
 */
class QdrantContainerConnectionDetailsFactory
		extends ContainerConnectionDetailsFactory<QdrantContainer, QdrantConnectionDetails> {

	@Override
	public QdrantConnectionDetails getContainerConnectionDetails(ContainerConnectionSource<QdrantContainer> source) {
		return new QdrantContainerConnectionDetails(source);
	}

	/**
	 * {@link QdrantConnectionDetails} backed by a {@link ContainerConnectionSource}.
	 */
	private static final class QdrantContainerConnectionDetails extends ContainerConnectionDetails<QdrantContainer>
			implements QdrantConnectionDetails {

		private QdrantContainerConnectionDetails(ContainerConnectionSource<QdrantContainer> source) {
			super(source);
		}

		@Override
		public String getHost() {
			return getContainer().getHost();
		}

		@Override
		public int getPort() {
			return getContainer().getMappedPort(6334);
		}

		@Override
		public @Nullable String getApiKey() {
			return getContainer().getEnvMap().get("QDRANT__SERVICE__API_KEY");
		}

	}

}
