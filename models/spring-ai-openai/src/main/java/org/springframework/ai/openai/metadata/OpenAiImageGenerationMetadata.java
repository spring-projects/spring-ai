/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.openai.metadata;

import java.util.Objects;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.image.ImageGenerationMetadata;

/**
 * Represents the metadata for image generation using the OpenAI Java SDK.
 *
 * @author Julien Dubois
 */
public class OpenAiImageGenerationMetadata implements ImageGenerationMetadata {

	private final @Nullable String revisedPrompt;

	/**
	 * Creates a new OpenAiImageGenerationMetadata.
	 * @param revisedPrompt the revised prompt used for generation
	 */
	public OpenAiImageGenerationMetadata(@Nullable String revisedPrompt) {
		this.revisedPrompt = revisedPrompt;
	}

	/**
	 * Gets the revised prompt that was used for image generation.
	 * @return the revised prompt, or null if not available
	 */
	public @Nullable String getRevisedPrompt() {
		return this.revisedPrompt;
	}

	@Override
	public String toString() {
		return "OpenAiImageGenerationMetadata{" + "revisedPrompt='" + this.revisedPrompt + '\'' + '}';
	}

	@Override
	public boolean equals(@Nullable Object o) {
		if (this == o) {
			return true;
		}
		if (!(o instanceof OpenAiImageGenerationMetadata that)) {
			return false;
		}
		return Objects.equals(this.revisedPrompt, that.revisedPrompt);
	}

	@Override
	public int hashCode() {
		return Objects.hash(this.revisedPrompt);
	}

}
