/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.chat.memory.repository.neo4j.autoconfigure;

import org.neo4j.driver.Driver;

import org.springframework.ai.chat.memory.repository.neo4j.Neo4jChatMemoryRepository;
import org.springframework.ai.chat.memory.repository.neo4j.Neo4jChatMemoryRepositoryConfig;
import org.springframework.ai.model.chat.memory.autoconfigure.ChatMemoryAutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

/**
 * {@link AutoConfiguration Auto-configuration} for {@link Neo4jChatMemoryRepository}.
 *
 * @author Enrico Rampazzo
 * @since 1.0.0
 * @deprecated since 2.1.0, for removal in 3.0.0, in favor of the session memory
 * auto-configuration, {@code SessionServiceAutoConfiguration} in
 * {@code spring-ai-autoconfigure-model-session}. There is no session store for Neo4j yet;
 * one is planned before 3.0.0, when this module is removed.
 */
@Deprecated(since = "2.1.0", forRemoval = true)
@SuppressWarnings("removal")
// Ordering is to make sure ChatMemoryRepository bean is neo4j one
@AutoConfiguration(before = ChatMemoryAutoConfiguration.class)
@ConditionalOnClass({ Neo4jChatMemoryRepository.class, Driver.class })
@EnableConfigurationProperties(Neo4jChatMemoryRepositoryProperties.class)
public class Neo4jChatMemoryRepositoryAutoConfiguration {

	@Bean
	@ConditionalOnMissingBean
	public Neo4jChatMemoryRepository neo4jChatMemoryRepository(Neo4jChatMemoryRepositoryProperties properties,
			Driver driver) {

		var builder = Neo4jChatMemoryRepositoryConfig.builder()
			.withMediaLabel(properties.getMediaLabel())
			.withMessageLabel(properties.getMessageLabel())
			.withMetadataLabel(properties.getMetadataLabel())
			.withSessionLabel(properties.getSessionLabel())
			.withToolCallLabel(properties.getToolCallLabel())
			.withToolResponseLabel(properties.getToolResponseLabel())
			.withDriver(driver);

		return new Neo4jChatMemoryRepository(builder.build());
	}

}
