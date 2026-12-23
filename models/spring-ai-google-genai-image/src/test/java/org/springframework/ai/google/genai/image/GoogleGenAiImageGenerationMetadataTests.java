/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.google.genai.image;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link GoogleGenAiImageGenerationMetadata}.
 *
 * @author Olivier Le Quellec
 */
class GoogleGenAiImageGenerationMetadataTests {

	@Test
	void gettersReturnConstructorValues() {
		GoogleGenAiImageGenerationMetadata metadata = new GoogleGenAiImageGenerationMetadata("enhanced prompt",
				"rai reason", "image/png", "gs://bucket/file.png");

		assertThat(metadata.getEnhancedPrompt()).isEqualTo("enhanced prompt");
		assertThat(metadata.getRaiFilteredReason()).isEqualTo("rai reason");
		assertThat(metadata.getMimeType()).isEqualTo("image/png");
		assertThat(metadata.getGcsUri()).isEqualTo("gs://bucket/file.png");
	}

	@Test
	void gettersReturnNullWhenNotSet() {
		GoogleGenAiImageGenerationMetadata metadata = new GoogleGenAiImageGenerationMetadata(null, null, null, null);

		assertThat(metadata.getEnhancedPrompt()).isNull();
		assertThat(metadata.getRaiFilteredReason()).isNull();
		assertThat(metadata.getMimeType()).isNull();
		assertThat(metadata.getGcsUri()).isNull();
	}

	@Test
	void equalsAndHashCodeForEqualObjects() {
		GoogleGenAiImageGenerationMetadata a = new GoogleGenAiImageGenerationMetadata("p", "r", "m", "g");
		GoogleGenAiImageGenerationMetadata b = new GoogleGenAiImageGenerationMetadata("p", "r", "m", "g");

		assertThat(a).isEqualTo(b);
		assertThat(a).hasSameHashCodeAs(b);
	}

	@Test
	void equalsReturnsTrueForSameReference() {
		GoogleGenAiImageGenerationMetadata a = new GoogleGenAiImageGenerationMetadata("p", "r", "m", "g");
		assertThat(a).isEqualTo(a);
	}

	@Test
	void equalsReturnsFalseForNullOrDifferentClass() {
		GoogleGenAiImageGenerationMetadata a = new GoogleGenAiImageGenerationMetadata("p", "r", "m", "g");
		assertThat(a).isNotEqualTo(null);
		assertThat(a).isNotEqualTo("not metadata");
	}

	@Test
	void equalsReturnsFalseForDifferentFieldValues() {
		GoogleGenAiImageGenerationMetadata base = new GoogleGenAiImageGenerationMetadata("p", "r", "m", "g");

		assertThat(base).isNotEqualTo(new GoogleGenAiImageGenerationMetadata("other", "r", "m", "g"));
		assertThat(base).isNotEqualTo(new GoogleGenAiImageGenerationMetadata("p", "other", "m", "g"));
		assertThat(base).isNotEqualTo(new GoogleGenAiImageGenerationMetadata("p", "r", "other", "g"));
		assertThat(base).isNotEqualTo(new GoogleGenAiImageGenerationMetadata("p", "r", "m", "other"));
	}

	@Test
	void toStringContainsAllFields() {
		GoogleGenAiImageGenerationMetadata metadata = new GoogleGenAiImageGenerationMetadata("p", "r", "m", "g");

		assertThat(metadata.toString()).contains("p").contains("r").contains("m").contains("g");
	}

}
