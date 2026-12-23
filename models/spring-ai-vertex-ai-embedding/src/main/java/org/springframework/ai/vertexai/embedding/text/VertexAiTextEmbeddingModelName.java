/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vertexai.embedding.text;

import org.springframework.ai.model.EmbeddingModelDescription;

/**
 * VertexAI Embedding Models: - <a href=
 * "https://cloud.google.com/vertex-ai/generative-ai/docs/model-reference/text-embeddings-api">Text
 * embeddings</a> - <a href=
 * "https://cloud.google.com/vertex-ai/generative-ai/docs/model-reference/multimodal-embeddings-api">Multimodal
 * embeddings</a>
 *
 * @author Christian Tzolov
 * @since 1.0.0
 */
public enum VertexAiTextEmbeddingModelName implements EmbeddingModelDescription {

	/**
	 * English model. Expires on May 14, 2025.
	 */
	TEXT_EMBEDDING_004("text-embedding-004", "004", 768, "English text model"),

	/**
	 * Multilingual model. Expires on May 14, 2025.
	 */
	TEXT_MULTILINGUAL_EMBEDDING_002("text-multilingual-embedding-002", "002", 768, "Multilingual text model");

	private final String modelVersion;

	private final String modelName;

	private final String description;

	private final int dimensions;

	VertexAiTextEmbeddingModelName(String value, String modelVersion, int dimensions, String description) {
		this.modelName = value;
		this.modelVersion = modelVersion;
		this.dimensions = dimensions;
		this.description = description;
	}

	@Override
	public String getName() {
		return this.modelName;
	}

	@Override
	public String getVersion() {
		return this.modelVersion;
	}

	@Override
	public int getDimensions() {
		return this.dimensions;
	}

	@Override
	public String getDescription() {
		return this.description;
	}

}
