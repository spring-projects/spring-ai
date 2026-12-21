/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.ollama.autoconfigure;

import org.junit.jupiter.api.Test;

import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author Christian Tzolov
 * @author Alexandros Pappas
 * @since 0.8.0
 */
public class OllamaEmbeddingAutoConfigurationTests {

	@Test
	public void propertiesTest() {

		new ApplicationContextRunner().withPropertyValues(
		// @formatter:off
			"spring.ai.ollama.base-url=TEST_BASE_URL",
				"spring.ai.ollama.embedding.options.model=MODEL_XYZ"
				// @formatter:on
		)

			.withConfiguration(BaseOllamaIT.ollamaAutoConfig(OllamaEmbeddingAutoConfiguration.class))
			.run(context -> {
				var embeddingProperties = context.getBean(OllamaEmbeddingProperties.class);
				var connectionProperties = context.getBean(OllamaConnectionProperties.class);

				assertThat(embeddingProperties.getModel()).isEqualTo("MODEL_XYZ");
				assertThat(connectionProperties.getBaseUrl()).isEqualTo("TEST_BASE_URL");
			});
	}

	@Test
	public void dimensionsPropertyIsBoundAndMappedToOptions() {

		new ApplicationContextRunner()
			.withPropertyValues("spring.ai.ollama.base-url=TEST_BASE_URL", "spring.ai.ollama.embedding.model=MODEL_XYZ",
					"spring.ai.ollama.embedding.dimensions=512")
			.withConfiguration(BaseOllamaIT.ollamaAutoConfig(OllamaEmbeddingAutoConfiguration.class))
			.run(context -> {
				var embeddingProperties = context.getBean(OllamaEmbeddingProperties.class);

				assertThat(embeddingProperties.getDimensions()).isEqualTo(512);
				assertThat(embeddingProperties.toOptions().getDimensions()).isEqualTo(512);
			});
	}

}
