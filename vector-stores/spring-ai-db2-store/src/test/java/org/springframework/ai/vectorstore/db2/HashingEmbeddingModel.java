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

package org.springframework.ai.vectorstore.db2;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;

/**
 * Deterministic bag-of-words embedding model for tests: each lower-cased word is hashed
 * into one of {@code dimensions} buckets and the result is L2-normalised, so texts that
 * share words are close and unrelated texts are far apart. It needs no download and no
 * API key. A small constant keeps every vector non-zero.
 *
 * @author Spring AI contributors
 */
final class HashingEmbeddingModel implements EmbeddingModel {

	private final int dimensions;

	HashingEmbeddingModel(int dimensions) {
		this.dimensions = dimensions;
	}

	@Override
	public float[] embed(Document document) {
		return embed(document.getText() != null ? document.getText() : "");
	}

	@Override
	public float[] embed(String text) {
		float[] vector = new float[this.dimensions];
		for (String word : text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+")) {
			if (!word.isEmpty()) {
				vector[Math.floorMod(word.hashCode(), this.dimensions)] += 1f;
			}
		}
		vector[0] += 0.001f;
		double norm = 0;
		for (float v : vector) {
			norm += v * v;
		}
		float scale = (float) (1 / Math.sqrt(norm));
		for (int i = 0; i < vector.length; i++) {
			vector[i] *= scale;
		}
		return vector;
	}

	@Override
	public EmbeddingResponse call(EmbeddingRequest request) {
		List<Embedding> embeddings = new ArrayList<>();
		for (int i = 0; i < request.getInstructions().size(); i++) {
			embeddings.add(new Embedding(embed(request.getInstructions().get(i)), i));
		}
		return new EmbeddingResponse(embeddings);
	}

	@Override
	public int dimensions() {
		return this.dimensions;
	}

}
