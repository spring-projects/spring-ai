/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.bedrock.cohere.autoconfigure;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.ai.bedrock.cohere.BedrockCohereEmbeddingModel;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit Tests for {@link BedrockCohereEmbeddingAutoConfiguration}'s conditional enabling
 * of models.
 *
 * @author Ilayaperumal Gopinathan
 */
public class BedrockCohereModelConfigurationTests {

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withConfiguration(AutoConfigurations.of(BedrockCohereEmbeddingAutoConfiguration.class))
		.withBean(JsonMapper.class, JsonMapper::new);

	@Test
	void embeddingModelActivation() {
		this.contextRunner
			.run(context -> assertThat(context.getBeansOfType(BedrockCohereEmbeddingModel.class)).isNotEmpty());

		this.contextRunner.withPropertyValues("spring.ai.model.embedding=none").run(context -> {
			assertThat(context.getBeansOfType(BedrockCohereEmbeddingProperties.class)).isEmpty();
			assertThat(context.getBeansOfType(BedrockCohereEmbeddingModel.class)).isEmpty();
		});

		this.contextRunner.withPropertyValues("spring.ai.model.embedding=bedrock-cohere").run(context -> {
			assertThat(context.getBeansOfType(BedrockCohereEmbeddingProperties.class)).isNotEmpty();
			assertThat(context.getBeansOfType(BedrockCohereEmbeddingModel.class)).isNotEmpty();
		});
	}

}
