/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.docker.compose.service.connection.opensearch;

import java.util.Map;

import org.jspecify.annotations.Nullable;

class OpenSearchEnvironment {

	private final @Nullable String password;

	OpenSearchEnvironment(Map<String, @Nullable String> env) {
		this.password = env.get("OPENSEARCH_INITIAL_ADMIN_PASSWORD");
	}

	@Nullable String getPassword() {
		return this.password;
	}

}
