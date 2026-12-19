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

package org.springframework.ai.embedding;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.document.Document;
import org.springframework.cache.Cache;
import org.springframework.util.Assert;

/**
 * An {@link EmbeddingModel} decorator that caches embeddings by input text, keyed on
 * model name, dimensions and the text itself, using Spring's {@link Cache} abstraction so
 * callers can pick Caffeine, Redis or any other {@link Cache} implementation.
 *
 * <p>
 * Not wired by default: wrap a delegate {@link EmbeddingModel} explicitly to opt in.
 * {@link #call(EmbeddingRequest)} looks up each input text, sends only the cache misses
 * to the delegate in a single batch, and merges the results back in the original request
 * order. Including the model name and dimensions in the cache key means switching
 * {@link EmbeddingOptions} never returns a stale vector from a different model or
 * configuration.
 *
 * @author Mohammed Ashfaq
 * @since 2.2.0
 */
public class CachingEmbeddingModel implements EmbeddingModel {

	private final EmbeddingModel delegate;

	private final Cache cache;

	/**
	 * Create a caching decorator around the given delegate.
	 * @param delegate the {@link EmbeddingModel} to call on a cache miss.
	 * @param cache the {@link Cache} used to store and look up embeddings.
	 */
	public CachingEmbeddingModel(EmbeddingModel delegate, Cache cache) {
		Assert.notNull(delegate, "delegate must not be null");
		Assert.notNull(cache, "cache must not be null");
		this.delegate = delegate;
		this.cache = cache;
	}

	@Override
	public EmbeddingResponse call(EmbeddingRequest request) {
		Assert.notNull(request, "request must not be null");
		List<String> inputs = request.getInstructions();
		EmbeddingOptions options = request.getOptions();

		float[][] outputs = new float[inputs.size()][];
		List<Integer> missIndexes = new ArrayList<>();
		List<String> missInputs = new ArrayList<>();

		for (int i = 0; i < inputs.size(); i++) {
			CacheKey key = cacheKey(inputs.get(i), options);
			float[] cached = this.cache.get(key, float[].class);
			if (cached != null) {
				outputs[i] = cached;
			}
			else {
				missIndexes.add(i);
				missInputs.add(inputs.get(i));
			}
		}

		if (missInputs.isEmpty()) {
			return toResponse(outputs, new EmbeddingResponseMetadata());
		}

		EmbeddingResponse missResponse = this.delegate.call(new EmbeddingRequest(missInputs, options));
		List<Embedding> missResults = missResponse.getResults();

		for (int i = 0; i < missIndexes.size(); i++) {
			int targetIndex = missIndexes.get(i);
			float[] output = missResults.get(i).getOutput();
			outputs[targetIndex] = output;
			this.cache.put(cacheKey(inputs.get(targetIndex), options), output);
		}

		return toResponse(outputs, missResponse.getMetadata());
	}

	@Override
	public float[] embed(Document document) {
		Assert.notNull(document, "document must not be null");
		String text = getEmbeddingContent(document);
		Assert.notNull(text, "document content to embed must not be null");
		return embed(text);
	}

	private CacheKey cacheKey(String text, @Nullable EmbeddingOptions options) {
		String model = options != null ? options.getModel() : null;
		Integer dimensions = options != null ? options.getDimensions() : null;
		return new CacheKey(model, dimensions, text);
	}

	private EmbeddingResponse toResponse(float[][] outputs, EmbeddingResponseMetadata metadata) {
		List<Embedding> embeddings = new ArrayList<>(outputs.length);
		for (int i = 0; i < outputs.length; i++) {
			embeddings.add(new Embedding(outputs[i], i));
		}
		return new EmbeddingResponse(embeddings, metadata);
	}

	private record CacheKey(@Nullable String model, @Nullable Integer dimensions, String text) {

	}

}
