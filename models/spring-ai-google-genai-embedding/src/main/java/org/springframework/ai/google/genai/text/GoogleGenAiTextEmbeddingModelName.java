/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.google.genai.text;

import org.springframework.ai.model.EmbeddingModelDescription;

/**
 * VertexAI Embedding Models: - <a href=
 * "https://cloud.google.com/vertex-ai/generative-ai/docs/model-reference/text-embeddings-api">Text
 * embeddings</a> - <a href=
 * "https://cloud.google.com/vertex-ai/generative-ai/docs/model-reference/multimodal-embeddings-api">Multimodal
 * embeddings</a>
 *
 * @author Christian Tzolov
 * @author Dan Dobrin
 * @since 1.0.0
 */
public enum GoogleGenAiTextEmbeddingModelName implements EmbeddingModelDescription {

	/**
	 * English model. Deprecated January 14, 2026; use GEMINI_EMBEDDING_001 for Gemini
	 * API.
	 */
	TEXT_EMBEDDING_004("text-embedding-004", "004", 768, "English text model"),

	/**
	 * Multilingual model. Expires on May 14, 2025.
	 */
	TEXT_MULTILINGUAL_EMBEDDING_002("text-multilingual-embedding-002", "002", 768, "Multilingual text model"),

	/**
	 * Recommended embedding model for Gemini API. Supports 100+ languages, 3072
	 * dimensions (configurable via outputDimensionality). Use this as default for API key
	 * mode.
	 */
	GEMINI_EMBEDDING_001("gemini-embedding-001", "001", 3072, "Multilingual embedding model");

	private final String modelVersion;

	private final String modelName;

	private final String description;

	private final int dimensions;

	GoogleGenAiTextEmbeddingModelName(String value, String modelVersion, int dimensions, String description) {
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
