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

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.core.document.Document;
import software.amazon.awssdk.services.s3vectors.S3VectorsClient;
import software.amazon.awssdk.services.s3vectors.model.DeleteVectorsRequest;
import software.amazon.awssdk.services.s3vectors.model.ListOutputVector;
import software.amazon.awssdk.services.s3vectors.model.ListVectorsRequest;
import software.amazon.awssdk.services.s3vectors.model.ListVectorsResponse;
import software.amazon.awssdk.services.s3vectors.model.QueryVectorsRequest;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.ai.vectorstore.s3.DocumentUtils;
import org.springframework.ai.vectorstore.s3.S3VectorStore;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * @author Jewoo Shin
 */
class S3VectorStoreTests {

	@Test
	void filterDeleteListsVectorsWithMetadataAndDeletesMatchingKeys() {
		S3VectorsClient s3VectorsClient = mock(S3VectorsClient.class);
		when(s3VectorsClient.listVectors(any(ListVectorsRequest.class))).thenReturn(ListVectorsResponse.builder()
			.vectors(vector("chunk-1", Map.of("fileId", "file-1", "page", 1)),
					vector("chunk-2", Map.of("fileId", "file-2", "page", 1)),
					vector("chunk-3", Map.of("fileId", "file-1", "page", 2)))
			.build());

		S3VectorStore vectorStore = vectorStore(s3VectorsClient);

		vectorStore.delete(new FilterExpressionBuilder().eq("fileId", "file-1").build());

		ArgumentCaptor<ListVectorsRequest> listRequestCaptor = ArgumentCaptor.forClass(ListVectorsRequest.class);
		verify(s3VectorsClient).listVectors(listRequestCaptor.capture());
		assertThat(listRequestCaptor.getValue().vectorBucketName()).isEqualTo("test-vector-bucket");
		assertThat(listRequestCaptor.getValue().indexName()).isEqualTo("test-index");
		assertThat(listRequestCaptor.getValue().returnMetadata()).isTrue();
		assertThat(listRequestCaptor.getValue().returnData()).isFalse();
		assertThat(listRequestCaptor.getValue().maxResults()).isEqualTo(500);

		ArgumentCaptor<DeleteVectorsRequest> deleteRequestCaptor = ArgumentCaptor.forClass(DeleteVectorsRequest.class);
		verify(s3VectorsClient).deleteVectors(deleteRequestCaptor.capture());
		assertThat(deleteRequestCaptor.getValue().keys()).containsExactly("chunk-1", "chunk-3");
		assertThat(deleteRequestCaptor.getValue().vectorBucketName()).isEqualTo("test-vector-bucket");
		assertThat(deleteRequestCaptor.getValue().indexName()).isEqualTo("test-index");

		verify(s3VectorsClient, never()).queryVectors(any(QueryVectorsRequest.class));
	}

	@Test
	void filterDeleteEvaluatesCompoundFilterExpressions() {
		S3VectorsClient s3VectorsClient = mock(S3VectorsClient.class);
		when(s3VectorsClient.listVectors(any(ListVectorsRequest.class))).thenReturn(ListVectorsResponse.builder()
			.vectors(vector("chunk-1", Map.of("fileId", "file-1", "page", 1)),
					vector("chunk-2", Map.of("fileId", "file-1", "page", 2)),
					vector("chunk-3", Map.of("fileId", "file-2", "page", 3)))
			.build());
		FilterExpressionBuilder builder = new FilterExpressionBuilder();

		S3VectorStore vectorStore = vectorStore(s3VectorsClient);

		vectorStore.delete(builder.and(builder.eq("fileId", "file-1"), builder.gte("page", 2)).build());

		ArgumentCaptor<DeleteVectorsRequest> deleteRequestCaptor = ArgumentCaptor.forClass(DeleteVectorsRequest.class);
		verify(s3VectorsClient).deleteVectors(deleteRequestCaptor.capture());
		assertThat(deleteRequestCaptor.getValue().keys()).containsExactly("chunk-2");
	}

	@Test
	void filterDeleteScansAllListVectorsPages() {
		S3VectorsClient s3VectorsClient = mock(S3VectorsClient.class);
		when(s3VectorsClient.listVectors(any(ListVectorsRequest.class))).thenReturn(
				ListVectorsResponse.builder()
					.vectors(vector("chunk-1", Map.of("fileId", "file-1")))
					.nextToken("next-page")
					.build(),
				ListVectorsResponse.builder().vectors(vector("chunk-2", Map.of("fileId", "file-1"))).build());

		S3VectorStore vectorStore = vectorStore(s3VectorsClient);

		vectorStore.delete(new FilterExpressionBuilder().eq("fileId", "file-1").build());

		ArgumentCaptor<ListVectorsRequest> listRequestCaptor = ArgumentCaptor.forClass(ListVectorsRequest.class);
		verify(s3VectorsClient, times(2)).listVectors(listRequestCaptor.capture());
		assertThat(listRequestCaptor.getAllValues()).extracting(ListVectorsRequest::nextToken)
			.containsExactly(null, "next-page");

		ArgumentCaptor<DeleteVectorsRequest> deleteRequestCaptor = ArgumentCaptor.forClass(DeleteVectorsRequest.class);
		verify(s3VectorsClient).deleteVectors(deleteRequestCaptor.capture());
		assertThat(deleteRequestCaptor.getValue().keys()).containsExactly("chunk-1", "chunk-2");
	}

	@Test
	void filterDeleteSplitsDeleteRequestsIntoBatches() {
		S3VectorsClient s3VectorsClient = mock(S3VectorsClient.class);
		List<ListOutputVector> vectors = IntStream.rangeClosed(1, 501)
			.mapToObj(index -> vector("chunk-" + index, Map.of("fileId", "file-1")))
			.toList();
		when(s3VectorsClient.listVectors(any(ListVectorsRequest.class)))
			.thenReturn(ListVectorsResponse.builder().vectors(vectors).build());

		S3VectorStore vectorStore = vectorStore(s3VectorsClient);

		vectorStore.delete(new FilterExpressionBuilder().eq("fileId", "file-1").build());

		ArgumentCaptor<DeleteVectorsRequest> deleteRequestCaptor = ArgumentCaptor.forClass(DeleteVectorsRequest.class);
		verify(s3VectorsClient, times(2)).deleteVectors(deleteRequestCaptor.capture());
		assertThat(deleteRequestCaptor.getAllValues().get(0).keys()).hasSize(500);
		assertThat(deleteRequestCaptor.getAllValues().get(1).keys()).containsExactly("chunk-501");
	}

	@Test
	void filterDeleteSkipsDeleteWhenNoVectorsMatch() {
		S3VectorsClient s3VectorsClient = mock(S3VectorsClient.class);
		when(s3VectorsClient.listVectors(any(ListVectorsRequest.class)))
			.thenReturn(ListVectorsResponse.builder().vectors(vector("chunk-1", Map.of("fileId", "file-2"))).build());

		S3VectorStore vectorStore = vectorStore(s3VectorsClient);

		vectorStore.delete(new FilterExpressionBuilder().eq("fileId", "file-1").build());

		verify(s3VectorsClient, never()).deleteVectors(any(DeleteVectorsRequest.class));
		verify(s3VectorsClient, never()).queryVectors(any(QueryVectorsRequest.class));
	}

	@Test
	void filterDeleteHandlesNotExpression() {
		S3VectorsClient s3VectorsClient = mock(S3VectorsClient.class);
		FilterExpressionBuilder b = new FilterExpressionBuilder();
		when(s3VectorsClient.listVectors(any(ListVectorsRequest.class))).thenReturn(ListVectorsResponse.builder()
			.vectors(vector("chunk-1", Map.of("fileId", "file-1")), vector("chunk-2", Map.of("fileId", "file-2")),
					vector("chunk-3", Map.of("fileId", "file-1")))
			.build());

		S3VectorStore vectorStore = vectorStore(s3VectorsClient);

		vectorStore.delete(b.not(b.eq("fileId", "file-2")).build());

		ArgumentCaptor<DeleteVectorsRequest> deleteRequestCaptor = ArgumentCaptor.forClass(DeleteVectorsRequest.class);
		verify(s3VectorsClient).deleteVectors(deleteRequestCaptor.capture());
		assertThat(deleteRequestCaptor.getValue().keys()).containsExactly("chunk-1", "chunk-3");
	}

	@Test
	void filterDeleteHandlesIsNullExpression() {
		S3VectorsClient s3VectorsClient = mock(S3VectorsClient.class);
		FilterExpressionBuilder b = new FilterExpressionBuilder();
		when(s3VectorsClient.listVectors(any(ListVectorsRequest.class))).thenReturn(ListVectorsResponse.builder()
			.vectors(vector("chunk-1", Map.of("fileId", "file-1")), vectorWithNullMetadata("chunk-2"),
					vector("chunk-3", Map.of("tag", "x")))
			.build());

		S3VectorStore vectorStore = vectorStore(s3VectorsClient);

		// Expect: chunk-2 (null metadata map) and chunk-3 (fileId key absent) both match
		vectorStore.delete(b.isNull("fileId").build());

		ArgumentCaptor<DeleteVectorsRequest> deleteRequestCaptor = ArgumentCaptor.forClass(DeleteVectorsRequest.class);
		verify(s3VectorsClient).deleteVectors(deleteRequestCaptor.capture());
		assertThat(deleteRequestCaptor.getValue().keys()).containsExactly("chunk-2", "chunk-3");
	}

	@Test
	void filterDeleteHandlesIsNotNullExpression() {
		S3VectorsClient s3VectorsClient = mock(S3VectorsClient.class);
		FilterExpressionBuilder b = new FilterExpressionBuilder();
		when(s3VectorsClient.listVectors(any(ListVectorsRequest.class))).thenReturn(ListVectorsResponse.builder()
			.vectors(vector("chunk-1", Map.of("fileId", "file-1")), vectorWithNullMetadata("chunk-2"),
					vector("chunk-3", Map.of("tag", "x")))
			.build());

		S3VectorStore vectorStore = vectorStore(s3VectorsClient);

		// Expect: only chunk-1 has a non-null fileId value
		vectorStore.delete(b.isNotNull("fileId").build());

		ArgumentCaptor<DeleteVectorsRequest> deleteRequestCaptor = ArgumentCaptor.forClass(DeleteVectorsRequest.class);
		verify(s3VectorsClient).deleteVectors(deleteRequestCaptor.capture());
		assertThat(deleteRequestCaptor.getValue().keys()).containsExactly("chunk-1");
	}

	@Test
	void filterDeleteComparesLargeIntegralMetadataExactly() {
		// 2^53, 2^53 + 1 and 2^53 + 2: the first two map to the same double
		S3VectorsClient s3VectorsClient = mock(S3VectorsClient.class);
		when(s3VectorsClient.listVectors(any(ListVectorsRequest.class))).thenReturn(ListVectorsResponse.builder()
			.vectors(vector("chunk-1", Map.of("tenantId", 9_007_199_254_740_992L)),
					vector("chunk-2", Map.of("tenantId", new BigDecimal("9007199254740993"))),
					vector("chunk-3", Map.of("tenantId", 9_007_199_254_740_994L)))
			.build());
		FilterExpressionBuilder builder = new FilterExpressionBuilder();

		S3VectorStore vectorStore = vectorStore(s3VectorsClient);

		vectorStore.delete(builder.eq("tenantId", 9_007_199_254_740_992L).build());
		vectorStore.delete(builder.in("tenantId", 9_007_199_254_740_993L).build());

		ArgumentCaptor<DeleteVectorsRequest> deleteRequestCaptor = ArgumentCaptor.forClass(DeleteVectorsRequest.class);
		verify(s3VectorsClient, times(2)).deleteVectors(deleteRequestCaptor.capture());
		assertThat(deleteRequestCaptor.getAllValues()).extracting(DeleteVectorsRequest::keys)
			.containsExactly(List.of("chunk-1"), List.of("chunk-2"));
	}

	@Test
	void filterDeleteRejectsLargeFloatingPointValuesForIntegralMetadata() {
		// 9007199254740992.0 (2^53) cannot be told apart from 2^53 + 1 as a double
		S3VectorsClient s3VectorsClient = mock(S3VectorsClient.class);
		when(s3VectorsClient.listVectors(any(ListVectorsRequest.class))).thenReturn(ListVectorsResponse.builder()
			.vectors(vector("chunk-1", Map.of("tenantId", 9_007_199_254_740_993L)))
			.build());
		FilterExpressionBuilder builder = new FilterExpressionBuilder();

		S3VectorStore vectorStore = vectorStore(s3VectorsClient);

		for (Filter.Expression filter : List.of(builder.eq("tenantId", 9_007_199_254_740_992.0).build(),
				builder.ne("tenantId", 9_007_199_254_740_992.0).build(),
				builder.in("tenantId", 9_007_199_254_740_992.0).build(),
				builder.nin("tenantId", -9_007_199_254_740_992.0).build(),
				builder.eq("tenantId", Double.POSITIVE_INFINITY).build(),
				builder.eq("tenantId", Float.NEGATIVE_INFINITY).build())) {
			assertThatIllegalArgumentException().isThrownBy(() -> vectorStore.delete(filter))
				.withMessageNotContaining("9007199254740993");
		}

		verify(s3VectorsClient, never()).deleteVectors(any(DeleteVectorsRequest.class));
	}

	@Test
	void filterDeleteRejectsUnsupportedNumberTypes() {
		S3VectorsClient s3VectorsClient = mock(S3VectorsClient.class);
		when(s3VectorsClient.listVectors(any(ListVectorsRequest.class))).thenReturn(ListVectorsResponse.builder()
			.vectors(vector("chunk-1", Map.of("tenantId", 9_007_199_254_740_993L)))
			.build());
		FilterExpressionBuilder builder = new FilterExpressionBuilder();

		S3VectorStore vectorStore = vectorStore(s3VectorsClient);

		for (Filter.Expression filter : List.of(builder.eq("tenantId", new AtomicLong(9_007_199_254_740_992L)).build(),
				builder.in("tenantId", new AtomicLong(9_007_199_254_740_992L)).build())) {
			assertThatIllegalArgumentException().isThrownBy(() -> vectorStore.delete(filter))
				.withMessageContaining("Unsupported Number type");
		}

		verify(s3VectorsClient, never()).deleteVectors(any(DeleteVectorsRequest.class));
	}

	@Test
	void filterDeleteDeletesNothingWhenRejectedOnLaterPage() {
		S3VectorsClient s3VectorsClient = mock(S3VectorsClient.class);
		when(s3VectorsClient.listVectors(any(ListVectorsRequest.class))).thenReturn(
				ListVectorsResponse.builder()
					.vectors(vector("chunk-1", Map.of("fileId", "file-1")))
					.nextToken("next-page")
					.build(),
				ListVectorsResponse.builder()
					.vectors(vector("chunk-2", Map.of("fileId", "file-2", "tenantId", 9_007_199_254_740_993L)))
					.build());
		FilterExpressionBuilder builder = new FilterExpressionBuilder();

		S3VectorStore vectorStore = vectorStore(s3VectorsClient);

		assertThatIllegalArgumentException().isThrownBy(() -> vectorStore.delete(
				builder.or(builder.eq("fileId", "file-1"), builder.eq("tenantId", 9_007_199_254_740_992.0)).build()));

		verify(s3VectorsClient, times(2)).listVectors(any(ListVectorsRequest.class));
		verify(s3VectorsClient, never()).deleteVectors(any(DeleteVectorsRequest.class));
	}

	@Test
	void filterDeleteComparesSmallFloatingPointValuesWithIntegralMetadata() {
		S3VectorsClient s3VectorsClient = mock(S3VectorsClient.class);
		when(s3VectorsClient.listVectors(any(ListVectorsRequest.class))).thenReturn(ListVectorsResponse.builder()
			.vectors(vector("chunk-1", Map.of("page", 1)), vector("chunk-2", Map.of("page", 2)),
					vector("chunk-3", Map.of("page", 9_007_199_254_740_991L)))
			.build());
		FilterExpressionBuilder builder = new FilterExpressionBuilder();

		S3VectorStore vectorStore = vectorStore(s3VectorsClient);

		vectorStore.delete(builder.eq("page", 1.0).build());
		vectorStore.delete(builder.ne("page", 1.0).build());
		vectorStore.delete(builder.eq("page", 9_007_199_254_740_991.0).build());

		ArgumentCaptor<DeleteVectorsRequest> deleteRequestCaptor = ArgumentCaptor.forClass(DeleteVectorsRequest.class);
		verify(s3VectorsClient, times(3)).deleteVectors(deleteRequestCaptor.capture());
		assertThat(deleteRequestCaptor.getAllValues()).extracting(DeleteVectorsRequest::keys)
			.containsExactly(List.of("chunk-1"), List.of("chunk-2", "chunk-3"), List.of("chunk-3"));
	}

	@Test
	void filterDeleteComparesDecimalMetadataByValue() {
		S3VectorsClient s3VectorsClient = mock(S3VectorsClient.class);
		when(s3VectorsClient.listVectors(any(ListVectorsRequest.class))).thenReturn(ListVectorsResponse.builder()
			.vectors(vector("chunk-1", Map.of("score", new BigDecimal("0.1"))),
					vector("chunk-2", Map.of("score", new BigDecimal("0.2"))))
			.build());

		S3VectorStore vectorStore = vectorStore(s3VectorsClient);

		vectorStore.delete(new FilterExpressionBuilder().eq("score", 0.1).build());

		ArgumentCaptor<DeleteVectorsRequest> deleteRequestCaptor = ArgumentCaptor.forClass(DeleteVectorsRequest.class);
		verify(s3VectorsClient).deleteVectors(deleteRequestCaptor.capture());
		assertThat(deleteRequestCaptor.getValue().keys()).containsExactly("chunk-1");
	}

	private static S3VectorStore vectorStore(S3VectorsClient s3VectorsClient) {
		return new S3VectorStore.Builder(s3VectorsClient, mock(EmbeddingModel.class))
			.vectorBucketName("test-vector-bucket")
			.indexName("test-index")
			.build();
	}

	private static ListOutputVector vector(String key, Map<String, Object> metadata) {
		return ListOutputVector.builder().key(key).metadata(metadata(metadata)).build();
	}

	private static ListOutputVector vectorWithNullMetadata(String key) {
		return ListOutputVector.builder().key(key).build();
	}

	private static Document metadata(Map<String, Object> metadata) {
		Map<String, Document> values = new LinkedHashMap<>(metadata.size());
		metadata.forEach((key, value) -> values.put(key, DocumentUtils.toDocument(value)));
		return Document.fromMap(values);
	}

}
