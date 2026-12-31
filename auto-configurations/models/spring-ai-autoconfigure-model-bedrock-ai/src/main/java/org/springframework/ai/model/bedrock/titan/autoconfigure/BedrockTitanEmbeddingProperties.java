/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.bedrock.titan.autoconfigure;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.bedrock.titan.BedrockTitanEmbeddingModel.InputType;
import org.springframework.ai.bedrock.titan.api.TitanEmbeddingBedrockApi.TitanEmbeddingModel;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Bedrock Titan Embedding autoconfiguration properties.
 *
 * @author Christian Tzolov
 * @since 0.8.0
 */
@ConfigurationProperties(BedrockTitanEmbeddingProperties.CONFIG_PREFIX)
public class BedrockTitanEmbeddingProperties {

	public static final String CONFIG_PREFIX = "spring.ai.bedrock.titan.embedding";

	/**
	 * Bedrock Titan Embedding generative name. Defaults to 'amazon.titan-embed-image-v1'.
	 */
	private String model = TitanEmbeddingModel.TITAN_EMBED_IMAGE_V1.id();

	/**
	 * Titan Embedding API input types. Could be either text or image (encoded in base64).
	 * Defaults to {@link InputType#IMAGE}.
	 */
	private InputType inputType = InputType.IMAGE;

	/**
	 * Titan Text Embeddings V2 dimensions. Only applicable for
	 * {@link TitanEmbeddingModel#TITAN_EMBED_TEXT_V2}.
	 */
	private @Nullable Integer dimensions;

	/**
	 * Titan Text Embeddings V2 normalization. Only applicable for
	 * {@link TitanEmbeddingModel#TITAN_EMBED_TEXT_V2}.
	 */
	private @Nullable Boolean normalize;

	public String getModel() {
		return this.model;
	}

	public void setModel(String model) {
		this.model = model;
	}

	public InputType getInputType() {
		return this.inputType;
	}

	public void setInputType(InputType inputType) {
		this.inputType = inputType;
	}

	public @Nullable Integer getDimensions() {
		return this.dimensions;
	}

	public void setDimensions(Integer dimensions) {
		this.dimensions = dimensions;
	}

	public @Nullable Boolean getNormalize() {
		return this.normalize;
	}

	public void setNormalize(Boolean normalize) {
		this.normalize = normalize;
	}

}
