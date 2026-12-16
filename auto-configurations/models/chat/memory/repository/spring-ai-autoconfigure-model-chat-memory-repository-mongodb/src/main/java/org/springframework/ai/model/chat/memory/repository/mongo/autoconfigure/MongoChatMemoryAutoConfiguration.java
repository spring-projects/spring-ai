/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.chat.memory.repository.mongo.autoconfigure;

import org.springframework.ai.chat.memory.repository.mongo.MongoChatMemoryRepository;
import org.springframework.ai.model.chat.memory.autoconfigure.ChatMemoryAutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.data.mongodb.core.MongoTemplate;

/**
 * Spring Boot autoconfiguration for {@link MongoChatMemoryRepository}.
 *
 * @author Łukasz Jernaś
 * @since 1.1.0
 */
// Ordering is to make sure ChatMemoryRepository bean is mongo one
@AutoConfiguration(before = ChatMemoryAutoConfiguration.class)
@EnableConfigurationProperties(MongoChatMemoryProperties.class)
public class MongoChatMemoryAutoConfiguration {

	@Bean
	@ConditionalOnMissingBean
	MongoChatMemoryRepository chatMemoryRepository(MongoTemplate mongoTemplate) {
		return MongoChatMemoryRepository.builder().mongoTemplate(mongoTemplate).build();
	}

}
