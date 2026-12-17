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

package org.springframework.ai.vectorstore.opensearch;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch._types.OpenSearchException;
import org.opensearch.client.opensearch._types.ShardStatistics;
import org.opensearch.client.opensearch.core.BulkRequest;
import org.opensearch.client.opensearch.core.BulkResponse;
import org.opensearch.client.opensearch.core.SearchRequest;
import org.opensearch.client.opensearch.core.SearchResponse;
import org.opensearch.client.opensearch.core.search.Hit;
import org.opensearch.client.opensearch.core.search.HitsMetadata;
import org.opensearch.client.opensearch.core.search.TotalHits;
import org.opensearch.client.opensearch.core.search.TotalHitsRelation;
import org.opensearch.client.opensearch.indices.GetIndexRequest;
import org.opensearch.client.opensearch.indices.GetIndexResponse;
import org.opensearch.client.opensearch.indices.IndexState;
import org.opensearch.client.opensearch.indices.OpenSearchIndicesClient;

import org.springframework.ai.document.Document;
import org.springframework.ai.document.DocumentMetadata;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.ai.vectorstore.opensearch.OpenSearchVectorStore.OpenSearchDocument;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link OpenSearchVectorStore}.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("OpenSearchVectorStore.doAdd() Tests")
class OpenSearchVectorStoreTest {

	@Mock
	private OpenSearchClient mockOpenSearchClient;

	@Mock
	private OpenSearchIndicesClient indices;

	@Mock
	private EmbeddingModel mockEmbeddingModel;

	@Mock
	private BulkResponse mockBulkResponse;

	@BeforeEach
	void setUp() throws IOException {
		// Use lenient to avoid UnnecessaryStubbingException
		lenient().when(this.mockEmbeddingModel.dimensions()).thenReturn(3);
		lenient().when(this.mockOpenSearchClient.indices()).thenReturn(this.indices);
		lenient().when(this.mockOpenSearchClient.bulk(any(BulkRequest.class))).thenReturn(this.mockBulkResponse);
		lenient().when(this.mockBulkResponse.errors()).thenReturn(false);
	}

	@ParameterizedTest(name = "manageDocumentIds={0}")
	@ValueSource(booleans = { true, false })
	@DisplayName("Should handle document ID management setting correctly")
	void shouldHandleDocumentIdManagementSetting(boolean manageDocumentIds) throws IOException {
		// Given
		when(this.mockEmbeddingModel.embed(any(), any(), any()))
			.thenReturn(List.of(new float[] { 0.1f, 0.2f, 0.3f }, new float[] { 0.4f, 0.5f, 0.6f }));

		OpenSearchVectorStore vectorStore = createVectorStore(manageDocumentIds);
		List<Document> documents = List.of(new Document("doc1", "content1", Map.of()),
				new Document("doc2", "content2", Map.of()));

		// When
		vectorStore.add(documents);

		// Then
		BulkRequest capturedRequest = captureBulkRequest();
		assertThat(capturedRequest.operations()).hasSize(2);

		verifyDocumentIdHandling(capturedRequest, manageDocumentIds);
	}

	@Test
	@DisplayName("Should handle single document correctly")
	void shouldHandleSingleDocumentCorrectly() throws IOException {
		// Given
		when(this.mockEmbeddingModel.embed(any(), any(), any())).thenReturn(List.of(new float[] { 0.1f, 0.2f, 0.3f }));

		OpenSearchVectorStore vectorStore = createVectorStore(true);
		Document document = new Document("test-id", "test content", Map.of("key", "value"));

		// When
		vectorStore.add(List.of(document));

		// Then
		BulkRequest capturedRequest = captureBulkRequest();
		var operation = capturedRequest.operations().get(0);

		assertThat(operation.isIndex()).isTrue();
		assertThat(operation.index().id()).isEqualTo("test-id");
		assertThat(operation.index().document()).isNotNull();
	}

	@Test
	@DisplayName("Should handle multiple documents with explicit IDs")
	void shouldHandleMultipleDocumentsWithExplicitIds() throws IOException {
		// Given
		when(this.mockEmbeddingModel.embed(any(), any(), any())).thenReturn(List.of(new float[] { 0.1f, 0.2f, 0.3f },
				new float[] { 0.4f, 0.5f, 0.6f }, new float[] { 0.7f, 0.8f, 0.9f }));

		OpenSearchVectorStore vectorStore = createVectorStore(true);
		List<Document> documents = List.of(new Document("doc1", "content1", Map.of()),
				new Document("doc2", "content2", Map.of()), new Document("doc3", "content3", Map.of()));

		// When
		vectorStore.add(documents);

		// Then
		BulkRequest capturedRequest = captureBulkRequest();
		assertThat(capturedRequest.operations()).hasSize(3);

		for (int i = 0; i < 3; i++) {
			var operation = capturedRequest.operations().get(i);
			assertThat(operation.isIndex()).isTrue();
			assertThat(operation.index().id()).isEqualTo("doc" + (i + 1));
		}
	}

	@Test
	@DisplayName("Should handle multiple documents without explicit IDs")
	void shouldHandleMultipleDocumentsWithoutExplicitIds() throws IOException {
		// Given
		when(this.mockEmbeddingModel.embed(any(), any(), any()))
			.thenReturn(List.of(new float[] { 0.1f, 0.2f, 0.3f }, new float[] { 0.4f, 0.5f, 0.6f }));

		OpenSearchVectorStore vectorStore = createVectorStore(false);
		List<Document> documents = List.of(new Document("doc1", "content1", Map.of()),
				new Document("doc2", "content2", Map.of()));

		// When
		vectorStore.add(documents);

		// Then
		BulkRequest capturedRequest = captureBulkRequest();
		assertThat(capturedRequest.operations()).hasSize(2);

		for (var operation : capturedRequest.operations()) {
			assertThat(operation.isIndex()).isTrue();
			assertThat(operation.index().id()).isNull();
		}
	}

	@Test
	@DisplayName("Should handle embedding model error")
	void shouldHandleEmbeddingModelError() {
		// Given
		when(this.mockEmbeddingModel.embed(any(), any(), any())).thenThrow(new RuntimeException("Embedding failed"));

		OpenSearchVectorStore vectorStore = createVectorStore(true);
		List<Document> documents = List.of(new Document("doc1", "content", Map.of()));

		// When & Then
		assertThatThrownBy(() -> vectorStore.add(documents)).isInstanceOf(RuntimeException.class)
			.hasMessageContaining("Embedding failed");
	}

	// Helper methods

	private OpenSearchVectorStore createVectorStore(boolean manageDocumentIds) {
		return OpenSearchVectorStore.builder(this.mockOpenSearchClient, this.mockEmbeddingModel)
			.manageDocumentIds(manageDocumentIds)
			.build();
	}

	private BulkRequest captureBulkRequest() throws IOException {
		ArgumentCaptor<BulkRequest> captor = ArgumentCaptor.forClass(BulkRequest.class);
		verify(this.mockOpenSearchClient).bulk(captor.capture());
		return captor.getValue();
	}

	private void verifyDocumentIdHandling(BulkRequest request, boolean shouldHaveExplicitIds) {
		for (int i = 0; i < request.operations().size(); i++) {
			var operation = request.operations().get(i);
			assertThat(operation.isIndex()).isTrue();

			if (shouldHaveExplicitIds) {
				assertThat(operation.index().id()).isEqualTo("doc" + (i + 1));
			}
			else {
				assertThat(operation.index().id()).isNull();
			}
		}
	}

	private void stubEmptySearch() throws IOException {
		when(this.mockOpenSearchClient.search(any(SearchRequest.class), eq(OpenSearchDocument.class)))
			.thenReturn(new SearchResponse.Builder<OpenSearchDocument>().hits(h -> h.hits(List.of()))
				.took(1)
				.timedOut(false)
				.shards(s -> s.total(1).successful(1).failed(0))
				.build());
	}

	@ParameterizedTest
	@CsvSource({ "2.18.0, float, 0.5", "2.19.0, ,", "3.0.0, float,", "2.19.0, byte, 0.5" })
	void exactCosineUsesTheIndexCreationVersion(String created, String type, Float expectedBoost) throws IOException {
		var state = IndexState.of(i -> i.settings(s -> s.index(b -> b.version(v -> v.createdString(created))))
			.mappings(m -> m.properties("embedding", p -> p.knnVector(k -> k.dimension(3).dataType(type)))));
		when(this.indices.get(any(GetIndexRequest.class)))
			.thenReturn(GetIndexResponse.of(r -> r.result(Map.of(OpenSearchVectorStore.DEFAULT_INDEX_NAME, state))));
		stubEmptySearch();
		var store = createVectorStore(true);
		var filter = new FilterExpressionBuilder().eq("country", "BG").build();
		store.similaritySearch(new float[] { 1, 0, 0 }, 3, 0.8, filter);
		store.similaritySearch(new float[] { 0, 1, 0 }, 3, 0.8, filter);

		var lookup = ArgumentCaptor.forClass(GetIndexRequest.class);
		verify(this.indices).get(lookup.capture());
		assertThat(lookup.getValue().human()).isTrue();
		var request = ArgumentCaptor.forClass(SearchRequest.class);
		verify(this.mockOpenSearchClient, times(2)).search(request.capture(), eq(OpenSearchDocument.class));
		assertThat(request.getValue().minScore()).isEqualTo(0.8);
		var score = request.getValue().query().scriptScore();
		assertThat(score.query().queryString().query()).isEqualTo("metadata.country:BG");
		assertThat(score.boost()).isEqualTo(expectedBoost);
		assertThat(score.script().inline().source()).isEqualTo("knn_score");
	}

	@ParameterizedTest
	@ValueSource(booleans = { true, false })
	void exactCosineUsesRawSimilarityForAliasesOrRestrictedMetadata(boolean alias) throws IOException {
		if (alias) {
			when(this.indices.get(any(GetIndexRequest.class)))
				.thenReturn(GetIndexResponse.of(r -> r.result(Map.of("concrete", IndexState.of(i -> i)))));
		}
		else {
			var forbidden = mock(OpenSearchException.class);
			when(forbidden.status()).thenReturn(403);
			when(this.indices.get(any(GetIndexRequest.class))).thenThrow(forbidden);
		}
		stubEmptySearch();
		createVectorStore(true).similaritySearch(new float[] { 1, 0, 0 }, 3, 0.8, null);
		var request = ArgumentCaptor.forClass(SearchRequest.class);
		verify(this.mockOpenSearchClient).search(request.capture(), eq(OpenSearchDocument.class));
		var score = request.getValue().query().scriptScore();
		assertThat(score.boost()).isNull();
		assertThat(score.script().inline().source()).contains("cosineSimilarity");
	}

	@Test
	void failedIndexLookupIsRetriedOnTheNextSearch() throws IOException {
		when(this.indices.get(any(GetIndexRequest.class))).thenThrow(new IOException("timeout"))
			.thenReturn(GetIndexResponse.of(r -> r.result(Map.of())));
		stubEmptySearch();
		var store = createVectorStore(true);
		float[] query = { 1, 0, 0 };
		assertThatThrownBy(() -> store.similaritySearch(query, 3, 0.8, null)).isInstanceOf(UncheckedIOException.class);
		assertThat(store.similaritySearch(query, 3, 0.8, null)).isEmpty();
		verify(this.indices, times(2)).get(any(GetIndexRequest.class));
	}

	@Test
	void otherMetricsDoNotRequireIndexMetadata() throws IOException {
		stubEmptySearch();
		createVectorStore(true).withSimilarityFunction("l2").similaritySearch(new float[] { 1, 0, 0 }, 3, 0.8, null);
		verify(this.indices, never()).get(any(GetIndexRequest.class));
		var request = ArgumentCaptor.forClass(SearchRequest.class);
		verify(this.mockOpenSearchClient).search(request.capture(), eq(OpenSearchDocument.class));
		var script = request.getValue().query().scriptScore().script().inline();
		assertThat(script.source()).isEqualTo("knn_score");
		assertThat(script.params().get("space_type").to(String.class)).isEqualTo("l2");
	}

	@Test
	@DisplayName("Should deserialize search results via OpenSearchDocument, not Document")
	void shouldDeserializeSearchResultsViaOpenSearchDocument() throws IOException {
		// Given
		when(this.indices.get(any(GetIndexRequest.class))).thenReturn(GetIndexResponse.of(r -> r.result(Map.of())));
		when(this.mockEmbeddingModel.embed(any(String.class))).thenReturn(new float[] { 0.1f, 0.2f, 0.3f });

		OpenSearchDocument openSearchDocument = new OpenSearchDocument("doc-1", "Spring AI is great",
				Map.of("author", "tester", "priority", 1), new float[] { 0.1f, 0.2f, 0.3f });

		Hit<OpenSearchDocument> hit = Hit.<OpenSearchDocument>builder()
			.id("doc-1")
			.index("spring-ai-document-index")
			.score(0.95)
			.source(openSearchDocument)
			.build();

		HitsMetadata<OpenSearchDocument> hitsMetadata = HitsMetadata.<OpenSearchDocument>builder()
			.hits(List.of(hit))
			.total(TotalHits.of(t -> t.value(1).relation(TotalHitsRelation.Eq)))
			.build();

		SearchResponse<OpenSearchDocument> searchResponse = new SearchResponse.Builder<OpenSearchDocument>()
			.hits(hitsMetadata)
			.took(1)
			.timedOut(false)
			.shards(ShardStatistics.of(s -> s.total(1).successful(1).failed(0)))
			.build();

		when(this.mockOpenSearchClient.search(any(org.opensearch.client.opensearch.core.SearchRequest.class),
				eq(OpenSearchDocument.class)))
			.thenReturn(searchResponse);

		OpenSearchVectorStore vectorStore = createVectorStore(true);

		// When
		List<Document> results = vectorStore.similaritySearch(
				org.springframework.ai.vectorstore.SearchRequest.builder().query("Spring AI").topK(1).build());

		// Then
		assertThat(results).hasSize(1);
		Document result = results.get(0);
		assertThat(result.getId()).isEqualTo("doc-1");
		assertThat(result.getText()).isEqualTo("Spring AI is great");
		assertThat(result.getMetadata()).containsEntry("author", "tester");
		assertThat(result.getMetadata()).containsEntry("priority", 1);
		assertThat(result.getMetadata()).containsKey(DocumentMetadata.DISTANCE.value());
		assertThat(result.getScore()).isEqualTo(0.95);
	}

}
