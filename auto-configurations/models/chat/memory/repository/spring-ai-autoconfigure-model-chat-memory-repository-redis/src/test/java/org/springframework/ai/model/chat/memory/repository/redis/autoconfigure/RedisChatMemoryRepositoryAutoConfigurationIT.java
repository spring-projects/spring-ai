/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.chat.memory.repository.redis.autoconfigure;

import java.time.Duration;

import com.redis.testcontainers.RedisStackContainer;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.containers.wait.strategy.WaitAllStrategy;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import org.springframework.ai.chat.memory.ChatMemoryRepository;
import org.springframework.ai.chat.memory.repository.redis.RedisChatMemoryRepository;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.data.redis.autoconfigure.DataRedisAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
@SuppressWarnings("removal")
class RedisChatMemoryRepositoryAutoConfigurationIT {

	@Container
	static RedisStackContainer redisContainer = new RedisStackContainer(
			RedisStackContainer.DEFAULT_IMAGE_NAME.withTag(RedisStackContainer.DEFAULT_TAG))
		.withExposedPorts(6379)
		.waitingFor(new WaitAllStrategy().withStrategy(Wait.forLogMessage(".*Ready to accept connections.*\\s", 1))
			.withStrategy(Wait.forListeningPort())
			.withStartupTimeout(Duration.ofSeconds(60)));

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withConfiguration(AutoConfigurations.of(RedisChatMemoryRepositoryAutoConfiguration.class,
				DataRedisAutoConfiguration.class))
		.withPropertyValues("spring.data.redis.host=" + redisContainer.getHost(),
				"spring.data.redis.port=" + redisContainer.getFirstMappedPort(),
				"spring.ai.chat.memory.repository.redis.host=" + redisContainer.getHost(),
				"spring.ai.chat.memory.repository.redis.port=" + redisContainer.getFirstMappedPort());

	@Test
	void autoConfigurationRegistersExpectedBeans() {
		this.contextRunner.run(context -> {
			assertThat(context).hasSingleBean(RedisChatMemoryRepository.class);
			assertThat(context).hasSingleBean(ChatMemoryRepository.class);
		});
	}

	@Test
	void customPropertiesAreApplied() {
		this.contextRunner
			.withPropertyValues("spring.ai.chat.memory.repository.redis.index-name=custom-index",
					"spring.ai.chat.memory.repository.redis.key-prefix=custom-prefix:",
					"spring.ai.chat.memory.repository.redis.time-to-live=300s",
					"spring.ai.chat.memory.repository.redis.initialize-schema=false",
					"spring.ai.chat.memory.repository.redis.max-conversation-ids=42",
					"spring.ai.chat.memory.repository.redis.max-messages-per-conversation=24")
			.run(context -> {
				RedisChatMemoryRepositoryProperties properties = context
					.getBean(RedisChatMemoryRepositoryProperties.class);
				assertThat(properties.getIndexName()).isEqualTo("custom-index");
				assertThat(properties.getKeyPrefix()).isEqualTo("custom-prefix:");
				assertThat(properties.getTimeToLive()).isEqualTo(Duration.ofSeconds(300));
				assertThat(properties.getInitializeSchema()).isFalse();
				assertThat(properties.getMaxConversationIds()).isEqualTo(42);
				assertThat(properties.getMaxMessagesPerConversation()).isEqualTo(24);

				RedisChatMemoryRepository chatMemory = context.getBean(RedisChatMemoryRepository.class);
				assertThat(chatMemory.getIndexName()).isEqualTo("custom-index");
			});
	}

	@Test
	void chatMemoryRepositoryIsProvidedByRedisChatMemory() {
		this.contextRunner.run(context -> {
			RedisChatMemoryRepository redisChatMemory = context.getBean(RedisChatMemoryRepository.class);
			ChatMemoryRepository repository = context.getBean(ChatMemoryRepository.class);

			assertThat(repository).isSameAs(redisChatMemory);
		});
	}

}
