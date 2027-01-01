/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.opensearch;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.opensearch.client.json.jackson.JacksonJsonpMapper;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch._types.ShardStatistics;
import org.opensearch.client.opensearch.core.BulkRequest;
import org.opensearch.client.opensearch.core.BulkResponse;
import org.opensearch.client.opensearch.core.SearchResponse;
import org.opensearch.client.opensearch.core.search.Hit;
import org.opensearch.client.opensearch.core.search.HitsMetadata;
import org.opensearch.client.opensearch.core.search.TotalHits;
import org.opensearch.client.opensearch.core.search.TotalHitsRelation;
import org.opensearch.client.opensearch.indices.CreateIndexRequest;
import org.opensearch.client.opensearch.indices.ExistsRequest;
import org.opensearch.client.opensearch.indices.OpenSearchIndicesClient;
import org.opensearch.client.transport.OpenSearchTransport;
import org.opensearch.client.transport.endpoints.BooleanResponse;

import org.springframework.ai.document.Document;
import org.springframework.ai.document.DocumentMetadata;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.opensearch.OpenSearchVectorStore.OpenSearchDocument;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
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
	private EmbeddingModel mockEmbeddingModel;

	@Mock
	private BulkResponse mockBulkResponse;

	@BeforeEach
	void setUp() throws IOException {
		// Use lenient to avoid UnnecessaryStubbingException
		lenient().when(this.mockEmbeddingModel.dimensions()).thenReturn(3);
		lenient().when(this.mockOpenSearchClient.bulk(any(BulkRequest.class))).thenReturn(this.mockBulkResponse);
		lenient().when(this.mockBulkResponse.errors()).thenReturn(false);
	}

	@Test
	void shouldApplyMappingsAndSettingsFromCustomIndexConfiguration() throws IOException {
		String mapping = """
				{
				  "mappings": {
				    "properties": {
				      "embedding": {
				        "type": "knn_vector", "dimension": 3,
				        "method": { "name": "hnsw", "engine": "lucene", "space_type": "cosinesimil" }
				      },
				      "content": { "type": "text", "analyzer": "standard" }
				    }
				  },
				  "settings": {
				    "index": { "knn": true, "number_of_shards": 1, "number_of_replicas": 0 }
				  }
				}
				""";

		CreateIndexRequest request = initializeIndex(mapping);

		assertThat(request.mappings().properties().get("embedding").knnVector().dimension()).isEqualTo(3);
		var method = request.mappings().properties().get("embedding").knnVector().method();
		assertThat(method.name()).isEqualTo("hnsw");
		assertThat(method.engine()).isEqualTo("lucene");
		assertThat(method.spaceType()).isEqualTo("cosinesimil");
		assertThat(request.mappings().properties().get("content").text().analyzer()).isEqualTo("standard");
		assertThat(request.settings().index().knn()).isTrue();
		assertThat(request.settings().index().numberOfShards()).isEqualTo(1);
		assertThat(request.settings().index().numberOfReplicas()).isZero();
	}

	@Test
	void shouldPreserveExistingMappingOnlyConfiguration() throws IOException {
		CreateIndexRequest request = initializeIndex("""
				{ "properties": { "embedding": { "type": "knn_vector", "dimension": %s } } }
				""");
		assertThat(request.mappings().properties().get("embedding").knnVector().dimension()).isEqualTo(3);
		assertThat(request.settings().knn()).isTrue();
	}

	@Test
	void shouldEnableKnnByDefaultWhenCustomSettingsOmitIt() throws IOException {
		CreateIndexRequest request = initializeIndex("""
				{
				  "mappings": { "properties": { "embedding": { "type": "knn_vector", "dimension": 3 } } },
				  "settings": { "number_of_replicas": 0 }
				}
				""");
		assertThat(request.settings().knn()).isTrue();
		assertThat(request.settings().numberOfReplicas()).isZero();
	}

	@Test
	void shouldEnableKnnWithinNestedIndexSettingsWhenOmitted() throws IOException {
		CreateIndexRequest request = initializeIndex("""
				{
				  "mappings": { "properties": { "embedding": { "type": "knn_vector", "dimension": 3 } } },
				  "settings": { "index": { "number_of_replicas": 0 } }
				}
				""");
		assertThat(request.settings().index().knn()).isTrue();
		assertThat(request.settings().index().numberOfReplicas()).isZero();
	}

	@Test
	void shouldRespectExplicitKnnSetting() throws IOException {
		CreateIndexRequest request = initializeIndex("""
				{
				  "mappings": { "properties": { "embedding": { "type": "knn_vector", "dimension": 3 } } },
				  "settings": { "index": { "knn": false } }
				}
				""");
		assertThat(request.settings().index().knn()).isFalse();
		assertThat(request.settings().knn()).isNull();
	}

	private CreateIndexRequest initializeIndex(String mapping) throws IOException {
		OpenSearchTransport transport = mock(OpenSearchTransport.class);
		when(this.mockOpenSearchClient._transport()).thenReturn(transport);
		when(this.mockOpenSearchClient.indices()).thenReturn(new OpenSearchIndicesClient(transport));
		when(transport.jsonpMapper()).thenReturn(new JacksonJsonpMapper());
		when(transport.performRequest(any(ExistsRequest.class), any(), any())).thenReturn(new BooleanResponse(false));
		OpenSearchVectorStore.builder(this.mockOpenSearchClient, this.mockEmbeddingModel)
			.mappingJson(mapping)
			.initializeSchema(true)
			.build()
			.afterPropertiesSet();

		ArgumentCaptor<CreateIndexRequest> captor = ArgumentCaptor.forClass(CreateIndexRequest.class);
		verify(transport).performRequest(captor.capture(), any(), any());
		return captor.getValue();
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

	@Test
	@DisplayName("Should deserialize search results via OpenSearchDocument, not Document")
	void shouldDeserializeSearchResultsViaOpenSearchDocument() throws IOException {
		// Given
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
