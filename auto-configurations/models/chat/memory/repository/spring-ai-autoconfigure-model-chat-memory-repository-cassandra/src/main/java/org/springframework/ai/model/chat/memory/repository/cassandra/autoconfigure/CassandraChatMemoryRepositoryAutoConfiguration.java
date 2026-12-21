/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.chat.memory.repository.cassandra.autoconfigure;

import com.datastax.oss.driver.api.core.CqlSession;

import org.springframework.ai.chat.memory.repository.cassandra.CassandraChatMemoryRepository;
import org.springframework.ai.chat.memory.repository.cassandra.CassandraChatMemoryRepositoryConfig;
import org.springframework.ai.model.chat.memory.autoconfigure.ChatMemoryAutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

/**
 * {@link AutoConfiguration Auto-configuration} for {@link CassandraChatMemoryRepository}.
 *
 * @author Mick Semb Wever
 * @author Jihoon Kim
 * @since 1.0.0
 * @deprecated since 2.1.0, for removal in 3.0.0, in favor of the session memory
 * auto-configuration, {@code SessionServiceAutoConfiguration} in
 * {@code spring-ai-autoconfigure-model-session}. There is no session store for Cassandra
 * yet; one is planned before 3.0.0, when this module is removed.
 */
@Deprecated(since = "2.1.0", forRemoval = true)
@SuppressWarnings("removal")
// Ordering is to make sure ChatMemoryRepository bean is cassandra one
@AutoConfiguration(before = ChatMemoryAutoConfiguration.class)
@ConditionalOnClass({ CassandraChatMemoryRepository.class, CqlSession.class })
@EnableConfigurationProperties(CassandraChatMemoryRepositoryProperties.class)
public class CassandraChatMemoryRepositoryAutoConfiguration {

	@Bean
	@ConditionalOnMissingBean
	public CassandraChatMemoryRepository cassandraChatMemoryRepository(
			CassandraChatMemoryRepositoryProperties properties, CqlSession cqlSession) {

		var builder = CassandraChatMemoryRepositoryConfig.builder()
			.withCqlSession(cqlSession)
			.withKeyspaceName(properties.getKeyspace())
			.withTableName(properties.getTable())
			.withMessagesColumnName(properties.getMessagesColumn());

		if (!properties.isInitializeSchema()) {
			builder.disallowSchemaChanges();
		}
		if (null != properties.getTimeToLive()) {
			builder.withTimeToLive(properties.getTimeToLive());
		}

		return CassandraChatMemoryRepository.create(builder.build());
	}

}
