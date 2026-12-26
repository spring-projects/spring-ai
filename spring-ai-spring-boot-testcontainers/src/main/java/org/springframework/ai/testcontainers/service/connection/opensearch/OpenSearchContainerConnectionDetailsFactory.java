/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.testcontainers.service.connection.opensearch;

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.opensearch.testcontainers.OpenSearchContainer;

import org.springframework.ai.vectorstore.opensearch.autoconfigure.OpenSearchConnectionDetails;
import org.springframework.boot.testcontainers.service.connection.ContainerConnectionDetailsFactory;
import org.springframework.boot.testcontainers.service.connection.ContainerConnectionSource;

/**
 * @author Eddú Meléndez
 */
class OpenSearchContainerConnectionDetailsFactory
		extends ContainerConnectionDetailsFactory<OpenSearchContainer<?>, OpenSearchConnectionDetails> {

	@Override
	public OpenSearchConnectionDetails getContainerConnectionDetails(
			ContainerConnectionSource<OpenSearchContainer<?>> source) {
		return new OpenSearchContainerConnectionDetails(source);
	}

	/**
	 * {@link OpenSearchConnectionDetails} backed by a {@link ContainerConnectionSource}.
	 */
	private static final class OpenSearchContainerConnectionDetails
			extends ContainerConnectionDetails<OpenSearchContainer<?>> implements OpenSearchConnectionDetails {

		private OpenSearchContainerConnectionDetails(ContainerConnectionSource<OpenSearchContainer<?>> source) {
			super(source);
		}

		@Override
		public List<String> getUris() {
			return List.of(getContainer().getHttpHostAddress());
		}

		@Override
		public @Nullable String getUsername() {
			return getContainer().isSecurityEnabled() ? getContainer().getUsername() : null;
		}

		@Override
		public @Nullable String getPassword() {
			return getContainer().isSecurityEnabled() ? getContainer().getPassword() : null;
		}

	}

}
