/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.testcontainers.service.connection.chroma;

import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.testcontainers.chromadb.ChromaDBContainer;

import org.springframework.ai.vectorstore.chroma.autoconfigure.ChromaConnectionDetails;
import org.springframework.boot.testcontainers.service.connection.ContainerConnectionDetailsFactory;
import org.springframework.boot.testcontainers.service.connection.ContainerConnectionSource;

/**
 * @author Eddú Meléndez
 */
class ChromaContainerConnectionDetailsFactory
		extends ContainerConnectionDetailsFactory<ChromaDBContainer, ChromaConnectionDetails> {

	@Override
	public ChromaConnectionDetails getContainerConnectionDetails(ContainerConnectionSource<ChromaDBContainer> source) {
		return new ChromaDBContainerConnectionDetails(source);
	}

	/**
	 * {@link ChromaConnectionDetails} backed by a {@link ContainerConnectionSource}.
	 */
	private static final class ChromaDBContainerConnectionDetails extends ContainerConnectionDetails<ChromaDBContainer>
			implements ChromaConnectionDetails {

		// Chroma version <= 0.4.x
		private static final String CHROMA_SERVER_AUTH_CREDENTIALS = "CHROMA_SERVER_AUTH_CREDENTIALS";

		// Chroma version >= 0.5.x
		private static final String CHROMA_SERVER_AUTHN_CREDENTIALS = "CHROMA_SERVER_AUTHN_CREDENTIALS";

		private ChromaDBContainerConnectionDetails(ContainerConnectionSource<ChromaDBContainer> source) {
			super(source);
		}

		@Override
		public String getHost() {
			return "http://%s".formatted(getContainer().getHost());
		}

		@Override
		public int getPort() {
			return getContainer().getMappedPort(8000);
		}

		@Override
		public @Nullable String getKeyToken() {
			Map<String, String> envVars = getContainer().getEnvMap();
			if (envVars.containsKey(CHROMA_SERVER_AUTH_CREDENTIALS)) {
				return envVars.get(CHROMA_SERVER_AUTH_CREDENTIALS);
			}
			return envVars.get(CHROMA_SERVER_AUTHN_CREDENTIALS);
		}

	}

}
