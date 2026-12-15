/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.vertexai.autoconfigure.embedding;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.vertexai.embedding.multimodal.VertexAiMultimodalEmbeddingOptions;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.DeprecatedConfigurationProperty;

/**
 * Configuration properties for Vertex AI Gemini Chat.
 *
 * @author Christian Tzolov
 * @author Sebastien Deleuze
 * @since 1.0.0
 */
@ConfigurationProperties(VertexAiMultimodalEmbeddingProperties.CONFIG_PREFIX)
public class VertexAiMultimodalEmbeddingProperties {

	public static final String CONFIG_PREFIX = "spring.ai.vertex.ai.embedding.multimodal";

	private @Nullable String model;

	private @Nullable Integer outputDimensionality;

	public @Nullable String getModel() {
		return this.model;
	}

	public void setModel(@Nullable String model) {
		this.model = model;
	}

	public @Nullable Integer getOutputDimensionality() {
		return this.outputDimensionality;
	}

	public void setOutputDimensionality(@Nullable Integer outputDimensionality) {
		this.outputDimensionality = outputDimensionality;
	}

	public VertexAiMultimodalEmbeddingOptions toOptions() {
		return VertexAiMultimodalEmbeddingOptions.builder()
			.model(this.model)
			.dimensions(this.outputDimensionality)
			.build();
	}

	private Options options = new Options();

	@DeprecatedConfigurationProperty(replacement = "spring.ai.vertex.ai.embedding.multimodal")
	@Deprecated(since = "2.0.0", forRemoval = true)
	public Options getOptions() {
		return this.options;
	}

	public void setOptions(Options options) {
		this.options = options;
	}

	public class Options {

		@DeprecatedConfigurationProperty(replacement = "spring.ai.vertex.ai.embedding.multimodal.model")
		@Deprecated(since = "2.0.0", forRemoval = true)
		public @Nullable String getModel() {
			return VertexAiMultimodalEmbeddingProperties.this.getModel();
		}

		public void setModel(@Nullable String model) {
			VertexAiMultimodalEmbeddingProperties.this.setModel(model);
		}

		@DeprecatedConfigurationProperty(replacement = "spring.ai.vertex.ai.embedding.multimodal.output-dimensionality")
		@Deprecated(since = "2.0.0", forRemoval = true)
		public @Nullable Integer getOutputDimensionality() {
			return VertexAiMultimodalEmbeddingProperties.this.getOutputDimensionality();
		}

		public void setOutputDimensionality(@Nullable Integer outputDimensionality) {
			VertexAiMultimodalEmbeddingProperties.this.setOutputDimensionality(outputDimensionality);
		}

	}

}
