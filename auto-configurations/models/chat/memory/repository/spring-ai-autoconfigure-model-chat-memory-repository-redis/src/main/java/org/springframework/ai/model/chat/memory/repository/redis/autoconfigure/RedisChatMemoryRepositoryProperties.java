/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.chat.memory.repository.redis.autoconfigure;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.chat.memory.repository.redis.RedisChatMemoryConfig;

/**
 * Configuration properties for Redis-based chat memory.
 *
 * @author Brian Sam-Bodden
 * @author guan xu
 * @since 2.0.1
 * @deprecated since 2.1.0, for removal in 3.0.0, in favor of the session memory
 * auto-configuration, {@code SessionServiceAutoConfiguration} in
 * {@code spring-ai-autoconfigure-model-session}. There is no session store for Redis yet;
 * one is planned before 3.0.0, when this module is removed.
 */
@Deprecated(since = "2.1.0", forRemoval = true)
@SuppressWarnings("removal")
public class RedisChatMemoryRepositoryProperties {

	public static final String CONFIG_PREFIX = "spring.ai.chat.memory.repository.redis";

	/**
	 * Redis server host.
	 */
	private String host = "localhost";

	/**
	 * Redis server port.
	 */
	private int port = 6379;

	/**
	 * Redis ACL username.
	 */
	private @Nullable String username;

	/**
	 * Redis server password.
	 */
	private @Nullable String password;

	/**
	 * Name of the Redis search index.
	 */
	private String indexName = RedisChatMemoryConfig.DEFAULT_INDEX_NAME;

	/**
	 * Key prefix for Redis chat memory entries.
	 */
	private String keyPrefix = RedisChatMemoryConfig.DEFAULT_KEY_PREFIX;

	/**
	 * Time to live for chat memory entries. Default is no expiration.
	 */
	private @Nullable Duration timeToLive;

	/**
	 * Whether to initialize the Redis schema. Default is true.
	 */
	private Boolean initializeSchema = true;

	/**
	 * Maximum number of conversation IDs to return (defaults to 1000).
	 */
	private Integer maxConversationIds = RedisChatMemoryConfig.DEFAULT_MAX_RESULTS;

	/**
	 * Maximum number of messages to return per conversation (defaults to 1000).
	 */
	private Integer maxMessagesPerConversation = RedisChatMemoryConfig.DEFAULT_MAX_RESULTS;

	/**
	 * Metadata field definitions for proper indexing. Compatible with RedisVL schema
	 * format. Example: <pre>
	 * spring.ai.chat.memory.repository.redis.metadata-fields[0].name=priority
	 * spring.ai.chat.memory.repository.redis.metadata-fields[0].type=tag
	 * spring.ai.chat.memory.repository.redis.metadata-fields[1].name=score
	 * spring.ai.chat.memory.repository.redis.metadata-fields[1].type=numeric
	 * </pre>
	 */
	private List<Map<String, String>> metadataFields = new ArrayList<>();

	public String getHost() {
		return this.host;
	}

	public void setHost(String host) {
		this.host = host;
	}

	public int getPort() {
		return this.port;
	}

	public void setPort(int port) {
		this.port = port;
	}

	public @Nullable String getUsername() {
		return this.username;
	}

	public void setUsername(@Nullable String username) {
		this.username = username;
	}

	public @Nullable String getPassword() {
		return this.password;
	}

	public void setPassword(@Nullable String password) {
		this.password = password;
	}

	public String getIndexName() {
		return this.indexName;
	}

	public void setIndexName(String indexName) {
		this.indexName = indexName;
	}

	public String getKeyPrefix() {
		return this.keyPrefix;
	}

	public void setKeyPrefix(String keyPrefix) {
		this.keyPrefix = keyPrefix;
	}

	public @Nullable Duration getTimeToLive() {
		return this.timeToLive;
	}

	public void setTimeToLive(@Nullable Duration timeToLive) {
		this.timeToLive = timeToLive;
	}

	public Boolean getInitializeSchema() {
		return this.initializeSchema;
	}

	public void setInitializeSchema(Boolean initializeSchema) {
		this.initializeSchema = initializeSchema;
	}

	public Integer getMaxConversationIds() {
		return this.maxConversationIds;
	}

	public void setMaxConversationIds(Integer maxConversationIds) {
		this.maxConversationIds = maxConversationIds;
	}

	public Integer getMaxMessagesPerConversation() {
		return this.maxMessagesPerConversation;
	}

	public void setMaxMessagesPerConversation(Integer maxMessagesPerConversation) {
		this.maxMessagesPerConversation = maxMessagesPerConversation;
	}

	public List<Map<String, String>> getMetadataFields() {
		return this.metadataFields;
	}

	public void setMetadataFields(List<Map<String, String>> metadataFields) {
		this.metadataFields = metadataFields;
	}

}
