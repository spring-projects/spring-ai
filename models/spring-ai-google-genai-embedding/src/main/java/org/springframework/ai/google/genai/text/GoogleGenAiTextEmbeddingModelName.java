/*
 * Copyright 2023-present the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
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
	GEMINI_EMBEDDING_001("gemini-embedding-001", "001", 3072, "Multilingual embedding model"),

	/**
	 * Multimodal embedding model, of which this module uses the text input only. 3072
	 * dimensions (configurable via outputDimensionality). Its embeddings can't be
	 * compared with those of another model, GEMINI_EMBEDDING_001 included. It takes no
	 * task type, so none is sent to it: state the task in the text instead.
	 * @since 2.1.1
	 */
	GEMINI_EMBEDDING_2("gemini-embedding-2", "2", 3072, "Multimodal embedding model");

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
