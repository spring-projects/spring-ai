/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.milvus;

import java.util.List;
import java.util.Map;

import com.google.gson.JsonObject;
import io.milvus.client.MilvusServiceClient;
import io.milvus.grpc.MutationResult;
import io.milvus.grpc.SearchResultData;
import io.milvus.grpc.SearchResults;
import io.milvus.param.R;
import io.milvus.param.collection.DescribeCollectionParam;
import io.milvus.param.dml.DeleteParam;
import io.milvus.param.dml.InsertParam;
import io.milvus.param.dml.SearchParam;
import io.milvus.response.QueryResultsWrapper.RowRecord;
import io.milvus.response.SearchResultsWrapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.ai.document.Document;
import org.springframework.ai.document.DocumentMetadata;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.model.EmbeddingUtils;
import org.springframework.ai.vectorstore.SearchRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit test class for {@link MilvusVectorStore}.
 *
 * @author waileong
 * @author Soby Chacko
 * @author Taewoong Kim
 */
@ExtendWith(MockitoExtension.class)
class MilvusVectorStoreTest {

	private static final String PARTITION_NAME = "tenant_partition";

	@Mock
	private MilvusServiceClient milvusClient;

	@Mock
	private EmbeddingModel embeddingModel;

	private MilvusVectorStore vectorStore;

	@BeforeEach
	void setUp() {
		this.vectorStore = MilvusVectorStore.builder(this.milvusClient, this.embeddingModel).build();
	}

	@Test
	void shouldSearchWithSuppliedEmbeddingWithoutCallingEmbeddingModel() {
		this.vectorStore = MilvusVectorStore.builder(this.milvusClient, this.embeddingModel)
			.embeddingDimension(3)
			.partitionName(PARTITION_NAME)
			.build();
		MilvusSearchRequest request = MilvusSearchRequest.milvusBuilder()
			.query("ignored")
			.topK(5)
			.nativeExpression("metadata[\"age\"] > 30")
			.filterExpression("age <= 30")
			.searchParamsJson("{\"nprobe\":128}")
			.build();
		when(this.milvusClient.search(any(SearchParam.class))).thenReturn(R.success(emptySearchResults()));

		assertThat(this.vectorStore.similaritySearch(new float[] { 1.0f, -2.0f, 3.0f }, request)).isEmpty();

		verifyNoInteractions(this.embeddingModel);
		verify(this.milvusClient, never()).describeCollection(any(DescribeCollectionParam.class));
		ArgumentCaptor<SearchParam> captor = ArgumentCaptor.forClass(SearchParam.class);
		verify(this.milvusClient).search(captor.capture());
		SearchParam param = captor.getValue();
		assertThat(param.getVectors()).isEqualTo(List.of(List.of(1.0f, -2.0f, 3.0f)));
		assertThat(param.getTopK()).isEqualTo(request.getTopK());
		assertThat(param.getPartitionNames()).containsExactly(PARTITION_NAME);
		assertThat(param.getExpr()).isEqualTo(request.getNativeExpression());
		assertThat(param.getParams()).isEqualTo(request.getSearchParamsJson());
	}

	@Test
	void shouldRetryUnavailableCollectionDimensionsOnTheNextSearch() {
		when(this.milvusClient.describeCollection(any(DescribeCollectionParam.class)))
			.thenReturn(R.failed(new IllegalStateException("Schema unavailable")));
		when(this.milvusClient.search(any(SearchParam.class))).thenReturn(R.success(emptySearchResults()));
		SearchRequest request = SearchRequest.builder().build();
		float[] embedding = { 1, 2, 3 };

		assertThat(this.vectorStore.similaritySearch(embedding, request)).isEmpty();
		verify(this.milvusClient).describeCollection(any(DescribeCollectionParam.class));
		assertThat(this.vectorStore.similaritySearch(embedding, request)).isEmpty();
		verify(this.milvusClient, times(2)).describeCollection(any(DescribeCollectionParam.class));
		verifyNoInteractions(this.embeddingModel);
	}

	private SearchResults emptySearchResults() {
		return SearchResults.newBuilder().setResults(SearchResultData.newBuilder().setNumQueries(1)).build();
	}

	@Test
	void shouldRejectQueryEmbeddingWithWrongDimensionBeforeSearching() {
		this.vectorStore = MilvusVectorStore.builder(this.milvusClient, this.embeddingModel)
			.embeddingDimension(3)
			.build();

		assertThatIllegalArgumentException()
			.isThrownBy(() -> this.vectorStore.similaritySearch(new float[] { 1, 2 }, SearchRequest.builder().build()))
			.withMessageContaining("dimension 2")
			.withMessageContaining("dimension 3");
		verifyNoInteractions(this.embeddingModel, this.milvusClient);
	}

	@Test
	void shouldPerformSimilaritySearchWithNativeExpression() {
		try (MockedStatic<EmbeddingUtils> mockedEmbeddingUtils = mockStatic(EmbeddingUtils.class);
				MockedConstruction<SearchResultsWrapper> mockedSearchResultsWrapper = mockConstruction(
						SearchResultsWrapper.class,
						(mock, context) -> when(mock.getRowRecords(0)).thenReturn(List.of()))) {

			String query = "sample query";
			MilvusSearchRequest request = MilvusSearchRequest.milvusBuilder()
				.query(query)
				.topK(5)
				.similarityThreshold(0.7)
				.nativeExpression("metadata[\"age\"] > 30") // this has higher priority
				.filterExpression("age <= 30") // this will be ignored
				.searchParamsJson("{\"nprobe\":128}")
				.build();

			SearchParam capturedParam = performSimilaritySearch(mockedEmbeddingUtils, request);
			assertThat(capturedParam.getTopK()).isEqualTo(request.getTopK());
			assertThat(capturedParam.getExpr()).isEqualTo(request.getNativeExpression());
			assertThat(capturedParam.getParams()).isEqualTo(request.getSearchParamsJson());
		}
	}

	@Test
	void shouldPerformSimilaritySearchWithFilterExpression() {
		try (MockedStatic<EmbeddingUtils> mockedEmbeddingUtils = mockStatic(EmbeddingUtils.class);
				MockedConstruction<SearchResultsWrapper> mockedSearchResultsWrapper = mockConstruction(
						SearchResultsWrapper.class,
						(mock, context) -> when(mock.getRowRecords(0)).thenReturn(List.of()))) {

			String query = "sample query";
			MilvusSearchRequest request = MilvusSearchRequest.milvusBuilder()
				.query(query)
				.topK(5)
				.similarityThreshold(0.7)
				.filterExpression("age > 30")
				.searchParamsJson("{\"nprobe\":128}")
				.build();

			SearchParam capturedParam = performSimilaritySearch(mockedEmbeddingUtils, request);

			assertThat(capturedParam.getTopK()).isEqualTo(request.getTopK());
			assertThat(capturedParam.getExpr()).isEqualTo("metadata[\"age\"] > 30"); // filter
			assertThat(capturedParam.getParams()).isEqualTo(request.getSearchParamsJson());
		}
	}

	@Test
	void shouldPerformSimilaritySearchWithFilterExpressionUsingCustomMetadataFieldName() {
		this.vectorStore = MilvusVectorStore.builder(this.milvusClient, this.embeddingModel)
			.metadataFieldName("meta")
			.build();

		try (MockedStatic<EmbeddingUtils> mockedEmbeddingUtils = mockStatic(EmbeddingUtils.class);
				MockedConstruction<SearchResultsWrapper> mockedSearchResultsWrapper = mockConstruction(
						SearchResultsWrapper.class,
						(mock, context) -> when(mock.getRowRecords(0)).thenReturn(List.of()))) {

			String query = "sample query";
			SearchRequest request = SearchRequest.builder()
				.query(query)
				.topK(5)
				.similarityThreshold(0.7)
				.filterExpression("age > 30")
				.build();

			SearchParam capturedParam = performSimilaritySearch(mockedEmbeddingUtils, request);

			assertThat(capturedParam.getExpr()).isEqualTo("meta[\"age\"] > 30");
		}
	}

	@Test
	void shouldPerformSimilaritySearchWithOriginalSearchRequest() {
		try (MockedStatic<EmbeddingUtils> mockedEmbeddingUtils = mockStatic(EmbeddingUtils.class);
				MockedConstruction<SearchResultsWrapper> mockedSearchResultsWrapper = mockConstruction(
						SearchResultsWrapper.class,
						(mock, context) -> when(mock.getRowRecords(0)).thenReturn(List.of()))) {

			String query = "sample query";
			SearchRequest request = SearchRequest.builder()
				.query(query)
				.topK(5)
				.similarityThreshold(0.7)
				.filterExpression("age > 30")
				.build();

			SearchParam capturedParam = performSimilaritySearch(mockedEmbeddingUtils, request);

			assertThat(capturedParam.getTopK()).isEqualTo(request.getTopK());
			assertThat(capturedParam.getExpr()).isEqualTo("metadata[\"age\"] > 30"); // filter
			assertThat(capturedParam.getParams()).isEqualTo("{}");
			assertThat(capturedParam.getPartitionNames()).isEmpty();
		}
	}

	@Test
	void shouldApplyPartitionNameWhenAddingDocuments() {
		this.vectorStore = MilvusVectorStore.builder(this.milvusClient, this.embeddingModel)
			.partitionName(PARTITION_NAME)
			.build();

		when(this.embeddingModel.embed(any(), any(), any())).thenReturn(List.of(new float[] { 1.0f, 2.0f, 3.0f }));
		when(this.milvusClient.insert(any(InsertParam.class)))
			.thenReturn(R.success(MutationResult.getDefaultInstance()));

		this.vectorStore.add(List.of(new Document("Spring AI partition test")));

		verify(this.milvusClient, never()).describeCollection(any(DescribeCollectionParam.class));
		ArgumentCaptor<InsertParam> captor = ArgumentCaptor.forClass(InsertParam.class);
		verify(this.milvusClient).insert(captor.capture());
		assertThat(captor.getValue().getPartitionName()).isEqualTo(PARTITION_NAME);
	}

	@Test
	void shouldIgnoreBlankPartitionNameWhenAddingDocuments() {
		this.vectorStore = MilvusVectorStore.builder(this.milvusClient, this.embeddingModel).partitionName(" ").build();

		when(this.embeddingModel.embed(any(), any(), any())).thenReturn(List.of(new float[] { 1.0f, 2.0f, 3.0f }));
		when(this.milvusClient.insert(any(InsertParam.class)))
			.thenReturn(R.success(MutationResult.getDefaultInstance()));

		this.vectorStore.doAdd(List.of(new Document("Spring AI partition test")));

		ArgumentCaptor<InsertParam> captor = ArgumentCaptor.forClass(InsertParam.class);
		verify(this.milvusClient).insert(captor.capture());
		assertThat(captor.getValue().getPartitionName()).isEmpty();
	}

	@Test
	void shouldApplyPartitionNameWhenDeletingByIdList() {
		this.vectorStore = MilvusVectorStore.builder(this.milvusClient, this.embeddingModel)
			.partitionName(PARTITION_NAME)
			.build();
		MutationResult mutationResult = MutationResult.newBuilder().setDeleteCnt(1).build();
		when(this.milvusClient.delete(any(DeleteParam.class))).thenReturn(R.success(mutationResult));

		this.vectorStore.doDelete(List.of("doc-1"));

		ArgumentCaptor<DeleteParam> captor = ArgumentCaptor.forClass(DeleteParam.class);
		verify(this.milvusClient).delete(captor.capture());
		assertThat(captor.getValue().getPartitionName()).isEqualTo(PARTITION_NAME);
	}

	@Test
	void shouldApplyPartitionNameWhenDeletingByFilterExpression() {
		this.vectorStore = MilvusVectorStore.builder(this.milvusClient, this.embeddingModel)
			.partitionName(PARTITION_NAME)
			.build();
		MutationResult mutationResult = MutationResult.newBuilder().setDeleteCnt(1).build();
		when(this.milvusClient.delete(any(DeleteParam.class))).thenReturn(R.success(mutationResult));

		this.vectorStore.delete("tenant == 'a'");

		verify(this.milvusClient, never()).describeCollection(any(DescribeCollectionParam.class));
		ArgumentCaptor<DeleteParam> captor = ArgumentCaptor.forClass(DeleteParam.class);
		verify(this.milvusClient).delete(captor.capture());
		assertThat(captor.getValue().getPartitionName()).isEqualTo(PARTITION_NAME);
	}

	@Test
	void shouldApplyPartitionNameWhenPerformingSimilaritySearch() {
		this.vectorStore = MilvusVectorStore.builder(this.milvusClient, this.embeddingModel)
			.partitionName(PARTITION_NAME)
			.build();

		try (MockedStatic<EmbeddingUtils> mockedEmbeddingUtils = mockStatic(EmbeddingUtils.class);
				MockedConstruction<SearchResultsWrapper> mockedSearchResultsWrapper = mockConstruction(
						SearchResultsWrapper.class,
						(mock, context) -> when(mock.getRowRecords(0)).thenReturn(List.of()))) {

			SearchRequest request = SearchRequest.builder().query("sample query").topK(5).build();

			SearchParam capturedParam = performSimilaritySearch(mockedEmbeddingUtils, request);

			assertThat(capturedParam.getPartitionNames()).containsExactly(PARTITION_NAME);
		}
	}

	@Test
	void shouldPreserveMetadataIntegerNumberTypesInSearchResults() {
		long externalId = 10_000_000_000_000_001L;
		JsonObject metadata = new JsonObject();
		metadata.addProperty("external_id", externalId);
		metadata.addProperty("priority", 7);
		metadata.addProperty("weight", 1.5);

		RowRecord rowRecord = new RowRecord();
		rowRecord.put(MilvusVectorStore.DOC_ID_FIELD_NAME, "doc-1");
		rowRecord.put(MilvusVectorStore.CONTENT_FIELD_NAME, "content");
		rowRecord.put(MilvusVectorStore.METADATA_FIELD_NAME, metadata);
		rowRecord.put(MilvusVectorStore.SIMILARITY_FIELD_NAME, 0.75f);

		try (MockedStatic<EmbeddingUtils> mockedEmbeddingUtils = mockStatic(EmbeddingUtils.class);
				MockedConstruction<SearchResultsWrapper> mockedSearchResultsWrapper = mockConstruction(
						SearchResultsWrapper.class,
						(mock, context) -> when(mock.getRowRecords(0)).thenReturn(List.of(rowRecord)))) {

			List<Float> mockVector = List.of(1.0f, 2.0f, 3.0f);
			mockedEmbeddingUtils.when(() -> EmbeddingUtils.toList(any())).thenReturn(mockVector);

			SearchResults mockResults = mock(SearchResults.class);
			when(mockResults.getResults()).thenReturn(SearchResultData.getDefaultInstance());
			when(this.milvusClient.search(any(SearchParam.class))).thenReturn(R.success(mockResults));

			List<Document> results = this.vectorStore
				.doSimilaritySearch(SearchRequest.builder().query("sample query").build());

			assertThat(results).hasSize(1);
			Map<String, Object> resultMetadata = results.get(0).getMetadata();
			assertThat(resultMetadata.get("external_id")).isInstanceOf(Long.class).isEqualTo(externalId);
			assertThat(resultMetadata.get("priority")).isInstanceOf(Long.class).isEqualTo(7L);
			assertThat(resultMetadata.get("weight")).isInstanceOf(Double.class).isEqualTo(1.5);
			assertThat(resultMetadata.get(DocumentMetadata.DISTANCE.value())).isEqualTo(0.25);
		}
	}

	@Test
	void shouldEscapeIdsWhenDeletingByIdList() {
		MutationResult mutationResult = MutationResult.newBuilder().setDeleteCnt(3).build();
		when(this.milvusClient.delete(any(DeleteParam.class))).thenReturn(R.success(mutationResult));

		// Ids crafted to break out of a naive `'<id>'` quoting and inject filter syntax,
		// plus values containing backslash, double quote and newline.
		List<String> ids = List.of("plain-id", "x' || doc_id != 'x", "with\"dquote", "back\\slash\nnewline");

		this.vectorStore.doDelete(ids);

		ArgumentCaptor<DeleteParam> captor = ArgumentCaptor.forClass(DeleteParam.class);
		verify(this.milvusClient).delete(captor.capture());

		// Every id must be rendered as a JSON-escaped double-quoted literal, matching
		// the escaping used by MilvusFilterExpressionConverter for Filter.Expression
		// values.
		assertThat(captor.getValue().getExpr()).isEqualTo(
				"doc_id in [\"plain-id\",\"x' || doc_id != 'x\",\"with\\\"dquote\",\"back\\\\slash\\nnewline\"]");
		assertThat(captor.getValue().getPartitionName()).isEmpty();
	}

	private SearchParam performSimilaritySearch(MockedStatic<EmbeddingUtils> mockedEmbeddingUtils,
			SearchRequest request) {
		List<Float> mockVector = List.of(1.0f, 2.0f, 3.0f);
		mockedEmbeddingUtils.when(() -> EmbeddingUtils.toList(any())).thenReturn(mockVector);

		SearchResults mockResults = mock(SearchResults.class);
		when(mockResults.getResults()).thenReturn(SearchResultData.getDefaultInstance());

		R<SearchResults> mockResponse = R.success(mockResults);
		when(this.milvusClient.search(any(SearchParam.class))).thenReturn(mockResponse);

		ArgumentCaptor<SearchParam> searchParamCaptor = ArgumentCaptor.forClass(SearchParam.class);

		List<Document> results = this.vectorStore.doSimilaritySearch(request);

		assertThat(results).isNotNull();
		verify(this.milvusClient).search(searchParamCaptor.capture());
		return searchParamCaptor.getValue();
	}

}
