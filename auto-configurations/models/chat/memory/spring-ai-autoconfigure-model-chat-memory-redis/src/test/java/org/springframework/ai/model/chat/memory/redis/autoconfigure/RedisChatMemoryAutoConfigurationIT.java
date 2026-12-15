/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.chat.memory.redis.autoconfigure;

import java.time.Duration;

import com.redis.testcontainers.RedisStackContainer;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.containers.wait.strategy.WaitAllStrategy;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import org.springframework.ai.chat.memory.ChatMemoryRepository;
import org.springframework.ai.chat.memory.repository.redis.RedisChatMemoryRepository;
import org.springframework.ai.model.chat.memory.repository.redis.autoconfigure.RedisChatMemoryRepositoryAutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.data.redis.autoconfigure.DataRedisAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
@SuppressWarnings("removal")
class RedisChatMemoryAutoConfigurationIT {

	@Container
	static RedisStackContainer redisContainer = new RedisStackContainer(
			RedisStackContainer.DEFAULT_IMAGE_NAME.withTag(RedisStackContainer.DEFAULT_TAG))
		.withExposedPorts(6379)
		.waitingFor(new WaitAllStrategy().withStrategy(Wait.forLogMessage(".*Ready to accept connections.*\\s", 1))
			.withStrategy(Wait.forListeningPort())
			.withStartupTimeout(Duration.ofSeconds(60)));

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withConfiguration(AutoConfigurations.of(RedisChatMemoryAutoConfiguration.class,
				RedisChatMemoryRepositoryAutoConfiguration.class, DataRedisAutoConfiguration.class))
		.withPropertyValues("spring.data.redis.host=" + redisContainer.getHost(),
				"spring.data.redis.port=" + redisContainer.getFirstMappedPort(),
				// Pass the same Redis connection properties to our chat memory properties
				"spring.ai.chat.memory.redis.host=" + redisContainer.getHost(),
				"spring.ai.chat.memory.redis.port=" + redisContainer.getFirstMappedPort());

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
			.withPropertyValues("spring.ai.chat.memory.redis.index-name=custom-index",
					"spring.ai.chat.memory.redis.key-prefix=custom-prefix:",
					"spring.ai.chat.memory.redis.time-to-live=300s")
			.run(context -> {
				RedisChatMemoryRepository chatMemory = context.getBean(RedisChatMemoryRepository.class);
				assertThat(chatMemory).isNotNull();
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
