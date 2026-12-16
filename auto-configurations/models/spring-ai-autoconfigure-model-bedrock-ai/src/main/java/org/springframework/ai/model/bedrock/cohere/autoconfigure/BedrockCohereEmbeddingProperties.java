/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.bedrock.cohere.autoconfigure;

import org.springframework.ai.bedrock.cohere.BedrockCohereEmbeddingOptions;
import org.springframework.ai.bedrock.cohere.api.CohereEmbeddingBedrockApi.CohereEmbeddingModel;
import org.springframework.ai.bedrock.cohere.api.CohereEmbeddingBedrockApi.CohereEmbeddingRequest;
import org.springframework.ai.bedrock.cohere.api.CohereEmbeddingBedrockApi.CohereEmbeddingRequest.InputType;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.DeprecatedConfigurationProperty;

/**
 * Bedrock Cohere Embedding autoconfiguration properties.
 *
 * @author Christian Tzolov
 * @author Sebastien Deleuze
 * @since 0.8.0
 */
@ConfigurationProperties(BedrockCohereEmbeddingProperties.CONFIG_PREFIX)
public class BedrockCohereEmbeddingProperties {

	public static final String CONFIG_PREFIX = "spring.ai.bedrock.cohere.embedding";

	/**
	 * whether Cohere functionality should be enabled.
	 */
	private boolean enabled;

	/**
	 * Bedrock Cohere Embedding generative name. Defaults to
	 * 'cohere.embed-multilingual-v3'.
	 */
	private String model = CohereEmbeddingModel.COHERE_EMBED_MULTILINGUAL_V3.id();

	public String getModel() {
		return this.model;
	}

	public void setModel(String model) {
		this.model = model;
	}

	public boolean isEnabled() {
		return this.enabled;
	}

	public void setEnabled(boolean enabled) {
		this.enabled = enabled;
	}

	private InputType inputType = InputType.SEARCH_DOCUMENT;

	private CohereEmbeddingRequest.Truncate truncate = CohereEmbeddingRequest.Truncate.NONE;

	public InputType getInputType() {
		return this.inputType;
	}

	public void setInputType(InputType inputType) {
		this.inputType = inputType;
	}

	public CohereEmbeddingRequest.Truncate getTruncate() {
		return this.truncate;
	}

	public void setTruncate(CohereEmbeddingRequest.Truncate truncate) {
		this.truncate = truncate;
	}

	public BedrockCohereEmbeddingOptions toOptions() {
		return BedrockCohereEmbeddingOptions.builder().inputType(this.inputType).truncate(this.truncate).build();
	}

	private Options options = new Options();

	@DeprecatedConfigurationProperty(replacement = "spring.ai.bedrock.cohere.embedding")
	@Deprecated(since = "2.0.0", forRemoval = true)
	public Options getOptions() {
		return this.options;
	}

	public void setOptions(Options options) {
		this.options = options;
	}

	public class Options {

		@DeprecatedConfigurationProperty(replacement = "spring.ai.bedrock.cohere.embedding.input-type")
		@Deprecated(since = "2.0.0", forRemoval = true)
		public InputType getInputType() {
			return BedrockCohereEmbeddingProperties.this.getInputType();
		}

		public void setInputType(InputType inputType) {
			BedrockCohereEmbeddingProperties.this.setInputType(inputType);
		}

		@DeprecatedConfigurationProperty(replacement = "spring.ai.bedrock.cohere.embedding.truncate")
		@Deprecated(since = "2.0.0", forRemoval = true)
		public CohereEmbeddingRequest.Truncate getTruncate() {
			return BedrockCohereEmbeddingProperties.this.getTruncate();
		}

		public void setTruncate(CohereEmbeddingRequest.Truncate truncate) {
			BedrockCohereEmbeddingProperties.this.setTruncate(truncate);
		}

	}

}
