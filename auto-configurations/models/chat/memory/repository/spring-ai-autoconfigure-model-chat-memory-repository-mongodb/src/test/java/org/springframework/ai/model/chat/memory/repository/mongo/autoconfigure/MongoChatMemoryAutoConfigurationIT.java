/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.chat.memory.repository.mongo.autoconfigure;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import org.springframework.ai.chat.memory.ChatMemoryRepository;
import org.springframework.ai.chat.memory.repository.mongo.Conversation;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.data.mongodb.autoconfigure.DataMongoAutoConfiguration;
import org.springframework.boot.mongodb.autoconfigure.MongoAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
@SpringBootTest(classes = MongoChatMemoryAutoConfigurationIT.TestConfiguration.class,
		webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestPropertySource(properties = { "spring.ai.chat.memory.repository.mongo.create-indices=true" })
@SuppressWarnings("removal")
class MongoChatMemoryAutoConfigurationIT {

	@Autowired
	private ChatMemoryRepository chatMemoryRepository;

	@Autowired
	private MongoTemplate mongoTemplate;

	@Container
	static MongoDBContainer mongoDbContainer = new MongoDBContainer("mongo:8.0.6");

	@DynamicPropertySource
	static void mongoProperties(DynamicPropertyRegistry registry) {
		registry.add("spring.mongodb.uri", mongoDbContainer::getReplicaSetUrl);
	}

	@Test
	void allMethodsShouldExecute() {
		var conversationId = UUID.randomUUID().toString();
		var systemMessage = new SystemMessage("Some system message");

		this.chatMemoryRepository.saveAll(conversationId, List.of(systemMessage));

		assertThat(this.chatMemoryRepository.findConversationIds().contains(conversationId)).isTrue();

		assertThat(this.chatMemoryRepository.findByConversationId(conversationId).size()).isEqualTo(1);

		this.chatMemoryRepository.deleteByConversationId(conversationId);

		assertThat(this.chatMemoryRepository.findByConversationId(conversationId).size()).isEqualTo(0);

	}

	@Test
	void indicesShouldBeCreated() {
		var conversationId = UUID.randomUUID().toString();
		var systemMessage = new SystemMessage("Some system message");

		this.chatMemoryRepository.saveAll(conversationId, List.of(systemMessage));

		assertThat(this.mongoTemplate.indexOps(Conversation.class).getIndexInfo().size()).isEqualTo(2);
	}

	@SpringBootConfiguration
	@ImportAutoConfiguration({ MongoAutoConfiguration.class, DataMongoAutoConfiguration.class,
			MongoChatMemoryAutoConfiguration.class, MongoChatMemoryIndexCreatorAutoConfiguration.class })
	static class TestConfiguration {

	}

}
