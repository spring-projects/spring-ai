/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.docker.compose.service.connection.chroma;

import java.util.Map;

import org.jspecify.annotations.Nullable;

class ChromaEnvironment {

	// Chroma version <= 0.4.x
	private static final String CHROMA_SERVER_AUTH_CREDENTIALS = "CHROMA_SERVER_AUTH_CREDENTIALS";

	// Chroma version >= 0.5.x
	private static final String CHROMA_SERVER_AUTHN_CREDENTIALS = "CHROMA_SERVER_AUTHN_CREDENTIALS";

	private final @Nullable String keyToken;

	ChromaEnvironment(Map<String, @Nullable String> env) {
		if (env.containsKey(CHROMA_SERVER_AUTH_CREDENTIALS)) {
			this.keyToken = env.get(CHROMA_SERVER_AUTH_CREDENTIALS);
			return;
		}
		this.keyToken = env.get(CHROMA_SERVER_AUTHN_CREDENTIALS);
	}

	public @Nullable String getKeyToken() {
		return this.keyToken;
	}

}
