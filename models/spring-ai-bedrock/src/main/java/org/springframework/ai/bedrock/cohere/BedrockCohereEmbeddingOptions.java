/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.bedrock.cohere;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.bedrock.cohere.api.CohereEmbeddingBedrockApi.CohereEmbeddingRequest.InputType;
import org.springframework.ai.bedrock.cohere.api.CohereEmbeddingBedrockApi.CohereEmbeddingRequest.Truncate;
import org.springframework.ai.embedding.EmbeddingOptions;

/**
 * Options for the Bedrock Cohere embedding API.
 *
 * @author Christian Tzolov
 * @author Thomas Vitale
 * @author Ilayaperumal Gopinathan
 * @author Sebastien Deleuze
 */
public class BedrockCohereEmbeddingOptions implements EmbeddingOptions {

	// @formatter:off
	/**
	 * Prepends special tokens to differentiate each type from one another. You should not mix
	 * different types together, except when mixing types for search and retrieval.
	 * In this case, embed your corpus with the search_document type and embedded queries with
	 * type search_query type.
	 */
	private final InputType inputType;

	/**
	 * Specifies how the API handles inputs longer than the maximum token length. If you specify LEFT or
	 * RIGHT, the model discards the input until the remaining input is exactly the maximum input token length for the
	 * model.
	 */
	private final Truncate truncate;

	// @formatter:on

	protected BedrockCohereEmbeddingOptions(@Nullable InputType inputType, @Nullable Truncate truncate) {
		this.inputType = inputType != null ? inputType : InputType.SEARCH_DOCUMENT;
		this.truncate = truncate != null ? truncate : Truncate.NONE;
	}

	public InputType getInputType() {
		return this.inputType;
	}

	public Truncate getTruncate() {
		return this.truncate;
	}

	@Override
	public @Nullable String getModel() {
		return null;
	}

	@Override
	public @Nullable Integer getDimensions() {
		return null;
	}

	public static BedrockCohereEmbeddingOptions.Builder builder() {
		return new Builder();
	}

	public static final class Builder {

		private @Nullable InputType inputType;

		private @Nullable Truncate truncate;

		public Builder inputType(@Nullable InputType inputType) {
			this.inputType = inputType;
			return this;
		}

		public Builder truncate(@Nullable Truncate truncate) {
			this.truncate = truncate;
			return this;
		}

		public BedrockCohereEmbeddingOptions build() {
			return new BedrockCohereEmbeddingOptions(this.inputType, this.truncate);
		}

	}

}
