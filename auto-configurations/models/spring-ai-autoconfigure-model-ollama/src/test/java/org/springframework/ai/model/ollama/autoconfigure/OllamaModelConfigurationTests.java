/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.ollama.autoconfigure;

import org.junit.jupiter.api.Test;

import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.ollama.OllamaDecisionModel;
import org.springframework.ai.ollama.OllamaEmbeddingModel;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit Tests for Ollama auto-configurations conditional enabling of models.
 *
 * @author Ilayaperumal Gopinathan
 */
public class OllamaModelConfigurationTests {

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner();

	@Test
	void chatModelActivation() {
		this.contextRunner.withConfiguration(BaseOllamaIT.ollamaAutoConfig(OllamaChatAutoConfiguration.class))
			.run(context -> {
				assertThat(context.getBeansOfType(OllamaChatProperties.class)).isNotEmpty();
				assertThat(context.getBeansOfType(OllamaChatModel.class)).isNotEmpty();
			});

		this.contextRunner.withConfiguration(BaseOllamaIT.ollamaAutoConfig(OllamaChatAutoConfiguration.class))
			.withPropertyValues("spring.ai.model.chat=none")
			.run(context -> {
				assertThat(context.getBeansOfType(OllamaChatProperties.class)).isEmpty();
				assertThat(context.getBeansOfType(OllamaChatModel.class)).isEmpty();
			});

		this.contextRunner.withConfiguration(BaseOllamaIT.ollamaAutoConfig(OllamaChatAutoConfiguration.class))
			.withPropertyValues("spring.ai.model.chat=ollama")
			.run(context -> {
				assertThat(context.getBeansOfType(OllamaChatProperties.class)).isNotEmpty();
				assertThat(context.getBeansOfType(OllamaChatModel.class)).isNotEmpty();
				assertThat(context.getBeansOfType(OllamaEmbeddingProperties.class)).isEmpty();
				assertThat(context.getBeansOfType(OllamaEmbeddingModel.class)).isEmpty();
			});
	}

	@Test
	void embeddingModelActivation() {
		this.contextRunner.withConfiguration(BaseOllamaIT.ollamaAutoConfig(OllamaEmbeddingAutoConfiguration.class))
			.run(context -> {
				assertThat(context.getBeansOfType(OllamaEmbeddingProperties.class)).isNotEmpty();
				assertThat(context.getBeansOfType(OllamaEmbeddingModel.class)).isNotEmpty();
			});

		this.contextRunner.withConfiguration(BaseOllamaIT.ollamaAutoConfig(OllamaEmbeddingAutoConfiguration.class))
			.withPropertyValues("spring.ai.model.embedding=none")
			.run(context -> {
				assertThat(context.getBeansOfType(OllamaEmbeddingProperties.class)).isEmpty();
				assertThat(context.getBeansOfType(OllamaEmbeddingModel.class)).isEmpty();
			});

		this.contextRunner.withConfiguration(BaseOllamaIT.ollamaAutoConfig(OllamaEmbeddingAutoConfiguration.class))
			.withPropertyValues("spring.ai.model.embedding=ollama")
			.run(context -> {
				assertThat(context.getBeansOfType(OllamaEmbeddingProperties.class)).isNotEmpty();
				assertThat(context.getBeansOfType(OllamaEmbeddingModel.class)).isNotEmpty();
			});
	}

	@Test
	void decisionModelActivation() {
		this.contextRunner.withConfiguration(BaseOllamaIT.ollamaAutoConfig(OllamaDecisionAutoConfiguration.class))
			.run(context -> {
				assertThat(context.getBeansOfType(OllamaDecisionProperties.class)).isNotEmpty();
				assertThat(context.getBeansOfType(OllamaDecisionModel.class)).isNotEmpty();
			});

		this.contextRunner.withConfiguration(BaseOllamaIT.ollamaAutoConfig(OllamaDecisionAutoConfiguration.class))
			.withPropertyValues("spring.ai.model.decision=none")
			.run(context -> {
				assertThat(context.getBeansOfType(OllamaDecisionProperties.class)).isEmpty();
				assertThat(context.getBeansOfType(OllamaDecisionModel.class)).isEmpty();
			});

		this.contextRunner
			.withConfiguration(BaseOllamaIT.ollamaAutoConfig(OllamaChatAutoConfiguration.class,
					OllamaDecisionAutoConfiguration.class))
			.withPropertyValues("spring.ai.model.decision=ollama", "spring.ai.model.chat=none")
			.run(context -> {
				assertThat(context.getBeansOfType(OllamaDecisionProperties.class)).isNotEmpty();
				assertThat(context.getBeansOfType(OllamaDecisionModel.class)).isNotEmpty();
				assertThat(context.getBeansOfType(OllamaChatModel.class)).isEmpty();
			});
	}

}
