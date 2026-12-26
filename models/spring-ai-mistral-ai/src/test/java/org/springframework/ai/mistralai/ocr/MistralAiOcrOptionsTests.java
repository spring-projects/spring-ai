/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mistralai.ocr;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@link MistralAiOcrOptions}.
 *
 * @author Alexandros Pappas
 * @author Sebastien Deleuze
 * @since 1.1.0
 */
class MistralAiOcrOptionsTests {

	@Test
	void testBuilderWithAllFields() {
		MistralAiOcrOptions options = MistralAiOcrOptions.builder()
			.model("custom-model")
			.id("test-id")
			.pages(List.of(0, 1, 2))
			.includeImageBase64(true)
			.imageLimit(5)
			.imageMinSize(100)
			.build();

		assertThat(options).extracting("model", "id", "pages", "includeImageBase64", "imageLimit", "imageMinSize")
			.containsExactly("custom-model", "test-id", List.of(0, 1, 2), true, 5, 100);
	}

	@Test
	void testEqualsAndHashCode() {
		MistralAiOcrOptions options1 = MistralAiOcrOptions.builder()
			.model("custom-model")
			.id("test-id")
			.pages(List.of(0, 1, 2))
			.includeImageBase64(true)
			.imageLimit(5)
			.imageMinSize(100)
			.build();

		MistralAiOcrOptions options2 = MistralAiOcrOptions.builder()
			.model("custom-model")
			.id("test-id")
			.pages(List.of(0, 1, 2))
			.includeImageBase64(true)
			.imageLimit(5)
			.imageMinSize(100)
			.build();

		assertThat(options1).isEqualTo(options2);
		assertThat(options1.hashCode()).isEqualTo(options2.hashCode());
	}

	@Test
	void testDefaultValues() {
		MistralAiOcrOptions options = MistralAiOcrOptions.builder().build();
		assertThat(options.getModel()).isEqualTo("mistral-ocr-latest");
		assertThat(options.getId()).isNull();
		assertThat(options.getPages()).isNull();
		assertThat(options.getIncludeImageBase64()).isNull();
		assertThat(options.getImageLimit()).isNull();
		assertThat(options.getImageMinSize()).isNull();
	}

	@Test
	void testGetters() {
		MistralAiOcrOptions options = MistralAiOcrOptions.builder()
			.model("my-model")
			.id("id-123")
			.pages(List.of(3, 4))
			.includeImageBase64(false)
			.imageLimit(2)
			.imageMinSize(50)
			.build();

		assertThat(options.getModel()).isEqualTo("my-model");
		assertThat(options.getId()).isEqualTo("id-123");
		assertThat(options.getPages()).isEqualTo(List.of(3, 4));
		assertThat(options.getIncludeImageBase64()).isFalse();
		assertThat(options.getImageLimit()).isEqualTo(2);
		assertThat(options.getImageMinSize()).isEqualTo(50);
	}

}
