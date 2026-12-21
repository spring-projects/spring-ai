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
 * An {@link EmbeddingModel} decorator that caches embeddings by input text, keyed on a
 * caller-supplied namespace plus the {@link EmbeddingOptions} model name, dimensions and
 * the text itself, using Spring's {@link Cache} abstraction so callers can pick Caffeine,
 * Redis or any other {@link Cache} implementation.
 *
 * <p>
 * Not wired by default: wrap a delegate {@link EmbeddingModel} explicitly to opt in.
 * {@link #call(EmbeddingRequest)} looks up each input text, sends only the cache misses
 * to the delegate in a single batch, and merges the results back in the original request
 * order.
 *
 * <p>
 * The {@code namespace} passed to the constructor should identify the delegate and its
 * configuration (for example {@code "openai:text-embedding-3-small"}). Requests that go
 * through the convenience methods ({@link #embed(String)}, {@link #embed(List)},
 * {@link #embedForResponse(List)}) carry no model or dimensions in their
 * {@link EmbeddingOptions}, so without a namespace two decorators sharing one persistent
 * {@link Cache} (for example a Redis-backed {@code CacheManager} bean with the same cache
 * name) could return a stale vector from a different delegate or a previously configured
 * default model. The namespace also does not cover provider-specific options beyond model
 * and dimensions, such as Vertex AI's {@code taskType}; requests that only differ in such
 * an option still collide on the same key, so give each distinct provider-option
 * configuration its own namespace, or its own {@link Cache} instance, if that matters for
 * the delegate in use.
 *
 * @author Mohammed Ashfaq
 * @since 2.2.0
 */
public class CachingEmbeddingModel implements EmbeddingModel {

	private final EmbeddingModel delegate;

	private final Cache cache;

	private final String namespace;

	/**
	 * Create a caching decorator around the given delegate.
	 * @param delegate the {@link EmbeddingModel} to call on a cache miss.
	 * @param cache the {@link Cache} used to store and look up embeddings.
	 * @param namespace identifies the delegate and its configuration, so that a
	 * {@link Cache} shared across more than one delegate or configuration cannot return a
	 * stale vector from a different one.
	 */
	public CachingEmbeddingModel(EmbeddingModel delegate, Cache cache, String namespace) {
		Assert.notNull(delegate, "delegate must not be null");
		Assert.notNull(cache, "cache must not be null");
		Assert.notNull(namespace, "namespace must not be null");
		this.delegate = delegate;
		this.cache = cache;
		this.namespace = namespace;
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
				outputs[i] = cached.clone();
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
			this.cache.put(cacheKey(inputs.get(targetIndex), options), output.clone());
		}

		return toResponse(outputs, missResponse.getMetadata());
	}

	@Override
	public float[] embed(Document document) {
		Assert.notNull(document, "document must not be null");
		String text = this.delegate.getEmbeddingContent(document);
		Assert.notNull(text, "document content to embed must not be null");
		return embed(text);
	}

	private CacheKey cacheKey(String text, @Nullable EmbeddingOptions options) {
		String model = options != null ? options.getModel() : null;
		Integer dimensions = options != null ? options.getDimensions() : null;
		return new CacheKey(this.namespace, model, dimensions, text);
	}

	private EmbeddingResponse toResponse(float[][] outputs, EmbeddingResponseMetadata metadata) {
		List<Embedding> embeddings = new ArrayList<>(outputs.length);
		for (int i = 0; i < outputs.length; i++) {
			embeddings.add(new Embedding(outputs[i], i));
		}
		return new EmbeddingResponse(embeddings, metadata);
	}

	private record CacheKey(String namespace, @Nullable String model, @Nullable Integer dimensions, String text) {

	}

}
