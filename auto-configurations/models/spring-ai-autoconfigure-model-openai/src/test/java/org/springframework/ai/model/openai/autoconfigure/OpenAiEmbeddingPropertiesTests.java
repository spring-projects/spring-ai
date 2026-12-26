/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.openai.autoconfigure;

import org.junit.jupiter.api.Test;

import org.springframework.ai.document.MetadataMode;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit Tests for {@link OpenAiCommonProperties} and {@link OpenAiEmbeddingProperties}.
 *
 * @author Christian Tzolov
 * @author Sebastien Deleuze
 * @author guan xu
 */
public class OpenAiEmbeddingPropertiesTests {

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner();

	@Test
	public void embeddingProperties() {

		this.contextRunner.withPropertyValues(
		// @formatter:off
				"spring.ai.openai.base-url=http://TEST.BASE.URL",
				"spring.ai.openai.api-key=abc123",
				"spring.ai.openai.embedding.options.model=MODEL_XYZ",
				"spring.ai.openai.embedding.options.dimensions=512")
				// @formatter:on
			.withConfiguration(AutoConfigurations.of(OpenAiEmbeddingAutoConfiguration.class))
			.run(context -> {
				var embeddingProperties = context.getBean(OpenAiEmbeddingProperties.class);
				var commonProperties = context.getBean(OpenAiCommonProperties.class);

				assertThat(commonProperties.getApiKey()).isEqualTo("abc123");
				assertThat(commonProperties.getBaseUrl()).isEqualTo("http://TEST.BASE.URL");

				assertThat(embeddingProperties.getModel()).isEqualTo("MODEL_XYZ");
				assertThat(embeddingProperties.getDimensions()).isEqualTo(512);
			});
	}

	@Test
	public void embeddingOptionsTest() {

		this.contextRunner
			.withPropertyValues(// @formatter:off
				"spring.ai.openai.api-key=API_KEY",
				"spring.ai.openai.base-url=http://TEST.BASE.URL",

				"spring.ai.openai.embedding.options.model=MODEL_XYZ",
				"spring.ai.openai.embedding.options.user=userXYZ",
				"spring.ai.openai.embedding.options.dimensions=1024",
				"spring.ai.openai.embedding.metadata-mode=NONE"
			)
			// @formatter:on
			.withConfiguration(AutoConfigurations.of(OpenAiEmbeddingAutoConfiguration.class))
			.run(context -> {
				var embeddingProperties = context.getBean(OpenAiEmbeddingProperties.class);
				var commonProperties = context.getBean(OpenAiCommonProperties.class);

				assertThat(commonProperties.getBaseUrl()).isEqualTo("http://TEST.BASE.URL");
				assertThat(commonProperties.getApiKey()).isEqualTo("API_KEY");

				assertThat(embeddingProperties.getModel()).isEqualTo("MODEL_XYZ");
				assertThat(embeddingProperties.getUser()).isEqualTo("userXYZ");
				assertThat(embeddingProperties.getDimensions()).isEqualTo(1024);
				assertThat(embeddingProperties.getMetadataMode()).isEqualTo(MetadataMode.NONE);
			});
	}

	@Test
	public void embeddingExtraBodyTest() {

		this.contextRunner
			.withPropertyValues(// @formatter:off
				"spring.ai.openai.api-key=API_KEY",
				"spring.ai.openai.base-url=http://TEST.BASE.URL",

				"spring.ai.openai.embedding.extra-body.key1=value1",
				"spring.ai.openai.embedding.extra-body.key2=123",
				"spring.ai.openai.embedding.extra-body.nested.key3=true"
			)
			// @formatter:on
			.withConfiguration(AutoConfigurations.of(OpenAiEmbeddingAutoConfiguration.class))
			.run(context -> {
				var embeddingProperties = context.getBean(OpenAiEmbeddingProperties.class);

				assertThat(embeddingProperties.getExtraBody()).isNotNull();
				assertThat(embeddingProperties.getExtraBody()).containsEntry("key1", "value1");
				assertThat(embeddingProperties.getExtraBody()).containsEntry("key2", "123");
				assertThat(embeddingProperties.getExtraBody()).containsKey("nested");

				var options = embeddingProperties.toOptions();
				assertThat(options.getExtraBody()).isNotNull();
				assertThat(options.getExtraBody()).containsEntry("key1", "value1");
				assertThat(options.getExtraBody()).containsEntry("key2", "123");
				assertThat(options.getExtraBody()).containsKey("nested");
			});
	}

}
