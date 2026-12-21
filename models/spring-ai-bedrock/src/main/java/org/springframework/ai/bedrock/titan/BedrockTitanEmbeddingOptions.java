/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.bedrock.titan;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.bedrock.titan.BedrockTitanEmbeddingModel.InputType;
import org.springframework.ai.embedding.EmbeddingOptions;
import org.springframework.util.Assert;

/**
 * Options for the Titan Embedding API.
 *
 * @author Wei Jiang
 * @author Thomas Vitale
 * @author Sebastien Deleuze
 */
public class BedrockTitanEmbeddingOptions implements EmbeddingOptions {

	/**
	 * Titan Embedding API input types. Could be either text or image (encoded in base64).
	 */
	private final @Nullable InputType inputType;

	private final @Nullable Integer dimensions;

	private final @Nullable Boolean normalize;

	protected BedrockTitanEmbeddingOptions(@Nullable InputType inputType, @Nullable Integer dimensions,
			@Nullable Boolean normalize) {
		this.inputType = inputType;
		this.dimensions = dimensions;
		this.normalize = normalize;
	}

	protected BedrockTitanEmbeddingOptions(@Nullable InputType inputType) {
		this(inputType, null, null);
	}

	public static BedrockTitanEmbeddingOptions.Builder builder() {
		return new Builder();
	}

	public @Nullable InputType getInputType() {
		return this.inputType;
	}

	@Override
	public @Nullable String getModel() {
		return null;
	}

	@Override
	public @Nullable Integer getDimensions() {
		return this.dimensions;
	}

	public @Nullable Boolean getNormalize() {
		return this.normalize;
	}

	public static final class Builder {

		private @Nullable InputType inputType;

		private @Nullable Integer dimensions;

		private @Nullable Boolean normalize;

		public Builder inputType(InputType inputType) {
			Assert.notNull(inputType, "input type can not be null.");

			this.inputType = inputType;
			return this;
		}

		public Builder dimensions(@Nullable Integer dimensions) {
			this.dimensions = dimensions;
			return this;
		}

		public Builder normalize(@Nullable Boolean normalize) {
			this.normalize = normalize;
			return this;
		}

		public BedrockTitanEmbeddingOptions build() {
			return new BedrockTitanEmbeddingOptions(this.inputType, this.dimensions, this.normalize);
		}

	}

}
