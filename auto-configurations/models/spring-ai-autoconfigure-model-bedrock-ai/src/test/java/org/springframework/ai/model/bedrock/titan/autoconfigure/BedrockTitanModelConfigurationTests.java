/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.bedrock.titan.autoconfigure;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.ai.bedrock.titan.BedrockTitanEmbeddingModel;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit Tests for {@link BedrockTitanEmbeddingAutoConfiguration}'s conditional enabling of
 * models.
 *
 * @author Ilayaperumal Gopinathan
 */
public class BedrockTitanModelConfigurationTests {

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withConfiguration(AutoConfigurations.of(BedrockTitanEmbeddingAutoConfiguration.class))
		.withBean(JsonMapper.class, JsonMapper::new);

	@Test
	void embeddingModelActivation() {
		this.contextRunner
			.run(context -> assertThat(context.getBeansOfType(BedrockTitanEmbeddingModel.class)).isNotEmpty());

		this.contextRunner.withPropertyValues("spring.ai.model.embedding=none").run(context -> {
			assertThat(context.getBeansOfType(BedrockTitanEmbeddingProperties.class)).isEmpty();
			assertThat(context.getBeansOfType(BedrockTitanEmbeddingModel.class)).isEmpty();
		});

		this.contextRunner.withPropertyValues("spring.ai.model.embedding=bedrock-titan").run(context -> {
			assertThat(context.getBeansOfType(BedrockTitanEmbeddingProperties.class)).isNotEmpty();
			assertThat(context.getBeansOfType(BedrockTitanEmbeddingModel.class)).isNotEmpty();
		});
	}

}
