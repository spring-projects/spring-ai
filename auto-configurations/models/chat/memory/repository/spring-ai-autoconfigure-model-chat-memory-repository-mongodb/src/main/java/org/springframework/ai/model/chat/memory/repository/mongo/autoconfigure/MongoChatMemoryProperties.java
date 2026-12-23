/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.chat.memory.repository.mongo.autoconfigure;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Properties for configuring the MongoDB ChatMemory repository.
 *
 * @author Łukasz Jernaś
 * @since 1.1.0
 * @deprecated since 2.1.0, for removal in 3.0.0, in favor of the session memory
 * auto-configuration, {@code SessionServiceAutoConfiguration} in
 * {@code spring-ai-autoconfigure-model-session}. There is no session store for MongoDB
 * yet; one is planned before 3.0.0, when this module is removed.
 */
@Deprecated(since = "2.1.0", forRemoval = true)
@ConfigurationProperties(MongoChatMemoryProperties.CONFIG_PREFIX)
public class MongoChatMemoryProperties {

	public static final String CONFIG_PREFIX = "spring.ai.chat.memory.repository.mongo";

	/**
	 * If the indexes should be automatically created on app startup. Note: Changing the
	 * TTL value will drop the TTL index and recreate it.
	 */
	private boolean createIndices = false;

	/**
	 * The time to live (TTL) for the conversation documents in the database. The default
	 * value is 0, which means that the documents will not expire.
	 */
	private Duration ttl = Duration.ZERO;

	public Duration getTtl() {
		return this.ttl;
	}

	public void setTtl(Duration ttl) {
		this.ttl = ttl;
	}

	public boolean isCreateIndices() {
		return this.createIndices;
	}

	public void setCreateIndices(boolean createIndices) {
		this.createIndices = createIndices;
	}

}
