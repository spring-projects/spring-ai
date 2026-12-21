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
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.ai.document.Document;
import org.springframework.cache.concurrent.ConcurrentMapCache;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * @author Mohammed Ashfaq
 */
@ExtendWith(MockitoExtension.class)
public class CachingEmbeddingModelTests {

	@Mock
	private EmbeddingModel delegate;

	private ConcurrentMapCache cache;

	private CachingEmbeddingModel cachingEmbeddingModel;

	@BeforeEach
	void setUp() {
		this.cache = new ConcurrentMapCache("embeddings");
		this.cachingEmbeddingModel = new CachingEmbeddingModel(this.delegate, this.cache, "test-model");
	}

	@Test
	void secondCallForSameTextSkipsDelegate() {
		given(this.delegate.call(any(EmbeddingRequest.class)))
			.willReturn(responseFor(new float[] { 0.1f, 0.2f, 0.3f }));

		float[] first = this.cachingEmbeddingModel.embed("hello");
		float[] second = this.cachingEmbeddingModel.embed("hello");

		assertThat(first).isEqualTo(new float[] { 0.1f, 0.2f, 0.3f });
		assertThat(second).isEqualTo(new float[] { 0.1f, 0.2f, 0.3f });
		verify(this.delegate, times(1)).call(any(EmbeddingRequest.class));
	}

	@Test
	void onlyMissesAreSentToDelegateAndResultsStayInOrder() {
		given(this.delegate.call(any(EmbeddingRequest.class))).willReturn(responseFor(new float[] { 1f, 0f }))
			.willReturn(responseFor(new float[] { 0f, 1f }));

		// Warm the cache for "cached" via a first call, then verify a mixed
		// cached/missing request only forwards the miss to the delegate.
		this.cachingEmbeddingModel.call(new EmbeddingRequest(List.of("cached"), null));

		EmbeddingRequest request = new EmbeddingRequest(List.of("cached", "missing"), null);
		EmbeddingResponse response = this.cachingEmbeddingModel.call(request);

		ArgumentCaptor<EmbeddingRequest> captor = ArgumentCaptor.forClass(EmbeddingRequest.class);
		verify(this.delegate, times(2)).call(captor.capture());
		assertThat(captor.getAllValues().get(1).getInstructions()).containsExactly("missing");

		List<Embedding> results = response.getResults();
		assertThat(results).hasSize(2);
		assertThat(results.get(0).getOutput()).isEqualTo(new float[] { 1f, 0f });
		assertThat(results.get(1).getOutput()).isEqualTo(new float[] { 0f, 1f });
	}

	@Test
	void allCacheHitsReturnEmptyResponseMetadataWithoutCallingDelegate() {
		given(this.delegate.call(any(EmbeddingRequest.class))).willReturn(responseFor(new float[] { 1f, 0f }));

		this.cachingEmbeddingModel.call(new EmbeddingRequest(List.of("cached"), null));
		EmbeddingResponse response = this.cachingEmbeddingModel.call(new EmbeddingRequest(List.of("cached"), null));

		assertThat(response.getMetadata().isEmpty()).isTrue();
		verify(this.delegate, times(1)).call(any(EmbeddingRequest.class));
	}

	@Test
	void duplicateTextsWithinOneBatchBothGetTheDelegateResult() {
		given(this.delegate.call(any(EmbeddingRequest.class)))
			.willReturn(responseFor(new float[] { 1f, 0f }, new float[] { 1f, 0f }));

		EmbeddingResponse response = this.cachingEmbeddingModel
			.call(new EmbeddingRequest(List.of("same", "same"), null));

		assertThat(response.getResults()).hasSize(2);
		assertThat(response.getResults().get(0).getOutput()).isEqualTo(new float[] { 1f, 0f });
		assertThat(response.getResults().get(1).getOutput()).isEqualTo(new float[] { 1f, 0f });
	}

	@Test
	void changingModelOptionDoesNotReturnStaleVector() {
		EmbeddingOptions modelA = EmbeddingOptions.builder().model("model-a").build();
		EmbeddingOptions modelB = EmbeddingOptions.builder().model("model-b").build();

		given(this.delegate.call(any(EmbeddingRequest.class))).willReturn(responseFor(new float[] { 1f, 0f }))
			.willReturn(responseFor(new float[] { 0f, 1f }));

		float[] fromModelA = this.cachingEmbeddingModel.call(new EmbeddingRequest(List.of("same text"), modelA))
			.getResult()
			.getOutput();
		float[] fromModelB = this.cachingEmbeddingModel.call(new EmbeddingRequest(List.of("same text"), modelB))
			.getResult()
			.getOutput();

		assertThat(fromModelA).isEqualTo(new float[] { 1f, 0f });
		assertThat(fromModelB).isEqualTo(new float[] { 0f, 1f });
		verify(this.delegate, times(2)).call(any(EmbeddingRequest.class));
	}

	@Test
	void differentNamespacesSharingOneCacheDoNotCollideOnDefaultOptions() {
		EmbeddingModel otherDelegate = org.mockito.Mockito.mock(EmbeddingModel.class);
		CachingEmbeddingModel other = new CachingEmbeddingModel(otherDelegate, this.cache, "other-model");

		given(this.delegate.call(any(EmbeddingRequest.class))).willReturn(responseFor(new float[] { 1f, 0f }));
		given(otherDelegate.call(any(EmbeddingRequest.class))).willReturn(responseFor(new float[] { 0f, 1f }));

		float[] fromFirst = this.cachingEmbeddingModel.embed("same text");
		float[] fromOther = other.embed("same text");

		assertThat(fromFirst).isEqualTo(new float[] { 1f, 0f });
		assertThat(fromOther).isEqualTo(new float[] { 0f, 1f });
	}

	@Test
	void repeatedCacheHitCallsDelegateOnlyOnce() {
		given(this.delegate.call(any(EmbeddingRequest.class))).willReturn(responseFor(new float[] { 0.5f, 0.5f }));

		this.cachingEmbeddingModel.embed("hello");
		float[] result = this.cachingEmbeddingModel.embed("hello");

		assertThat(result).isEqualTo(new float[] { 0.5f, 0.5f });
		verify(this.delegate, times(1)).call(any(EmbeddingRequest.class));
	}

	@Test
	void mutatingAReturnedVectorDoesNotCorruptTheCache() {
		given(this.delegate.call(any(EmbeddingRequest.class))).willReturn(responseFor(new float[] { 1f, 2f }));

		float[] first = this.cachingEmbeddingModel.embed("hello");
		first[0] = 999f;
		float[] second = this.cachingEmbeddingModel.embed("hello");

		assertThat(second).isEqualTo(new float[] { 1f, 2f });
	}

	@Test
	void embedDocumentDelegatesGetEmbeddingContentToTheWrappedModelAndCaches() {
		EmbeddingModel contentAwareDelegate = org.mockito.Mockito.mock(EmbeddingModel.class);
		CachingEmbeddingModel decorator = new CachingEmbeddingModel(contentAwareDelegate, this.cache,
				"content-aware-model");
		Document document = new Document("doc text", Map.of("section", "intro"));

		given(contentAwareDelegate.getEmbeddingContent(document)).willReturn("doc text [section: intro]");
		given(contentAwareDelegate.call(any(EmbeddingRequest.class)))
			.willReturn(responseFor(new float[] { 0.2f, 0.4f, 0.6f }));

		float[] result = decorator.embed(document);

		assertThat(result).isEqualTo(new float[] { 0.2f, 0.4f, 0.6f });
		ArgumentCaptor<EmbeddingRequest> captor = ArgumentCaptor.forClass(EmbeddingRequest.class);
		verify(contentAwareDelegate, times(1)).call(captor.capture());
		assertThat(captor.getValue().getInstructions()).containsExactly("doc text [section: intro]");

		float[] secondResult = decorator.embed("doc text [section: intro]");
		assertThat(secondResult).isEqualTo(new float[] { 0.2f, 0.4f, 0.6f });
		verify(contentAwareDelegate, times(1)).call(any(EmbeddingRequest.class));
	}

	@Test
	void embedDocumentWithPlainDelegateUsesDefaultEmbeddingContent() {
		Document document = new Document("doc text", Map.of("k", "v"));

		// A bare Mockito mock does not invoke the interface's default
		// getEmbeddingContent(Document) method, so stub it the way a delegate that
		// hasn't overridden it (i.e. uses EmbeddingModel's default) would behave.
		given(this.delegate.getEmbeddingContent(document)).willReturn(document.getText());
		given(this.delegate.call(any(EmbeddingRequest.class)))
			.willReturn(responseFor(new float[] { 0.2f, 0.4f, 0.6f }));

		float[] result = this.cachingEmbeddingModel.embed(document);

		assertThat(result).isEqualTo(new float[] { 0.2f, 0.4f, 0.6f });
		verify(this.delegate, times(1)).call(any(EmbeddingRequest.class));

		float[] secondResult = this.cachingEmbeddingModel.embed("doc text");
		assertThat(secondResult).isEqualTo(new float[] { 0.2f, 0.4f, 0.6f });
		verify(this.delegate, times(1)).call(any(EmbeddingRequest.class));
	}

	private EmbeddingResponse responseFor(float[]... vectors) {
		List<Embedding> embeddings = new ArrayList<>();
		for (int i = 0; i < vectors.length; i++) {
			embeddings.add(new Embedding(vectors[i], i));
		}
		return new EmbeddingResponse(embeddings);
	}

}
