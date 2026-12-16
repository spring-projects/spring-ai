/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.chat.memory.autoconfigure;

import org.junit.jupiter.api.Test;

import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.ChatMemoryRepository;
import org.springframework.ai.chat.memory.InMemoryChatMemoryRepository;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ChatMemoryAutoConfiguration}.
 *
 * @author Thomas Vitale
 */
@SuppressWarnings("removal")
class ChatMemoryAutoConfigurationTests {

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withConfiguration(AutoConfigurations.of(ChatMemoryAutoConfiguration.class));

	@Test
	void defaultConfiguration() {
		this.contextRunner.run(context -> {
			assertThat(context).hasSingleBean(ChatMemoryRepository.class);
			assertThat(context).hasSingleBean(ChatMemory.class);
		});
	}

	@Test
	void whenChatMemoryRepositoryExists() {
		this.contextRunner.withUserConfiguration(CustomChatMemoryRepositoryConfiguration.class).run(context -> {
			assertThat(context).hasSingleBean(ChatMemoryRepository.class);
			assertThat(context).hasBean("customChatMemoryRepository");
			assertThat(context).doesNotHaveBean("chatMemoryRepository");
		});
	}

	@Test
	void whenChatMemoryExists() {
		this.contextRunner.withUserConfiguration(CustomChatMemoryRepositoryConfiguration.class).run(context -> {
			assertThat(context).hasSingleBean(ChatMemoryRepository.class);
			assertThat(context).hasBean("customChatMemoryRepository");
			assertThat(context).doesNotHaveBean("chatMemoryRepository");
		});
	}

	@Configuration(proxyBeanMethods = false)
	static class CustomChatMemoryRepositoryConfiguration {

		private final ChatMemoryRepository customChatMemoryRepository = new InMemoryChatMemoryRepository();

		@Bean
		ChatMemoryRepository customChatMemoryRepository() {
			return this.customChatMemoryRepository;
		}

	}

	@Configuration(proxyBeanMethods = false)
	static class CustomChatMemoryConfiguration {

		private final ChatMemory customChatMemory = MessageWindowChatMemory.builder().build();

		@Bean
		ChatMemory customChatMemory() {
			return this.customChatMemory;
		}

	}

}
