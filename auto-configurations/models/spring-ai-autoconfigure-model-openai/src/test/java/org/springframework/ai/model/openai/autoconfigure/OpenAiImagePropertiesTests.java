/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.openai.autoconfigure;

import org.junit.jupiter.api.Test;

import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit Tests for {@link OpenAiCommonProperties} and {@link OpenAiImageProperties}.
 *
 * @author Christian Tzolov
 * @author Sebastien Deleuze
 */
public class OpenAiImagePropertiesTests {

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner();

	@Test
	public void imageProperties() {

		this.contextRunner.withPropertyValues(
		// @formatter:off
				"spring.ai.openai.base-url=http://TEST.BASE.URL",
				"spring.ai.openai.api-key=abc123",
				"spring.ai.openai.image.options.model=MODEL_XYZ",
				"spring.ai.openai.image.options.n=2")
				// @formatter:on
			.withConfiguration(AutoConfigurations.of(OpenAiImageAutoConfiguration.class))
			.run(context -> {
				var imageProperties = context.getBean(OpenAiImageProperties.class);
				var commonProperties = context.getBean(OpenAiCommonProperties.class);

				assertThat(commonProperties.getApiKey()).isEqualTo("abc123");
				assertThat(commonProperties.getBaseUrl()).isEqualTo("http://TEST.BASE.URL");

				assertThat(imageProperties.getModel()).isEqualTo("MODEL_XYZ");
				assertThat(imageProperties.getN()).isEqualTo(2);
			});
	}

	@Test
	public void imageOptionsTest() {

		this.contextRunner
			.withPropertyValues(// @formatter:off
				"spring.ai.openai.api-key=API_KEY",
				"spring.ai.openai.base-url=http://TEST.BASE.URL",

				"spring.ai.openai.image.options.model=MODEL_XYZ",
				"spring.ai.openai.image.options.n=3",
				"spring.ai.openai.image.options.width=1024",
				"spring.ai.openai.image.options.height=1792",
				"spring.ai.openai.image.options.quality=hd",
				"spring.ai.openai.image.options.response-format=url",
				"spring.ai.openai.image.options.size=1024x1792",
				"spring.ai.openai.image.options.style=vivid",
				"spring.ai.openai.image.options.user=userXYZ"
			)
			// @formatter:on
			.withConfiguration(AutoConfigurations.of(OpenAiImageAutoConfiguration.class))
			.run(context -> {
				var imageProperties = context.getBean(OpenAiImageProperties.class);
				var commonProperties = context.getBean(OpenAiCommonProperties.class);

				assertThat(commonProperties.getBaseUrl()).isEqualTo("http://TEST.BASE.URL");
				assertThat(commonProperties.getApiKey()).isEqualTo("API_KEY");

				assertThat(imageProperties.getModel()).isEqualTo("MODEL_XYZ");
				assertThat(imageProperties.getN()).isEqualTo(3);
				assertThat(imageProperties.getWidth()).isEqualTo(1024);
				assertThat(imageProperties.getHeight()).isEqualTo(1792);
				assertThat(imageProperties.getQuality()).isEqualTo("hd");
				assertThat(imageProperties.getResponseFormat()).isEqualTo("url");
				assertThat(imageProperties.getSize()).isEqualTo("1024x1792");
				assertThat(imageProperties.getStyle()).isEqualTo("vivid");
				assertThat(imageProperties.getUser()).isEqualTo("userXYZ");
			});
	}

}
