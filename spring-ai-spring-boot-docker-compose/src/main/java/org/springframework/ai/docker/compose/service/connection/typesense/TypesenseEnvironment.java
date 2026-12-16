/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.docker.compose.service.connection.typesense;

import java.util.Map;

import org.jspecify.annotations.Nullable;

class TypesenseEnvironment {

	private final @Nullable String apiKey;

	TypesenseEnvironment(Map<String, @Nullable String> env) {
		this.apiKey = env.get("TYPESENSE_API_KEY");
	}

	public @Nullable String getApiKey() {
		return this.apiKey;
	}

}
