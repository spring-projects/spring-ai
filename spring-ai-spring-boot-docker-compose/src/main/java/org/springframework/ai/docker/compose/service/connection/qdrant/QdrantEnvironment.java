/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.docker.compose.service.connection.qdrant;

import java.util.Map;

import org.jspecify.annotations.Nullable;

class QdrantEnvironment {

	private final @Nullable String apiKey;

	QdrantEnvironment(Map<String, @Nullable String> env) {
		this.apiKey = env.get("QDRANT__SERVICE__API_KEY");
	}

	public @Nullable String getApiKey() {
		return this.apiKey;
	}

}
