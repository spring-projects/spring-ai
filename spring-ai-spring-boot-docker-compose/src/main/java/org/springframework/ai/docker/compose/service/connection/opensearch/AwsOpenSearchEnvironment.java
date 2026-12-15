/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.docker.compose.service.connection.opensearch;

import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

class AwsOpenSearchEnvironment {

	private final String region;

	private final String accessKey;

	private final String secretKey;

	AwsOpenSearchEnvironment(Map<String, @Nullable String> env) {
		this.region = Objects.requireNonNull(env.getOrDefault("DEFAULT_REGION", "us-east-1"));
		this.accessKey = Objects.requireNonNull(env.getOrDefault("AWS_ACCESS_KEY_ID", "test"));
		this.secretKey = Objects.requireNonNull(env.getOrDefault("AWS_SECRET_ACCESS_KEY", "test"));
	}

	public String getRegion() {
		return this.region;
	}

	public String getAccessKey() {
		return this.accessKey;
	}

	public String getSecretKey() {
		return this.secretKey;
	}

}
