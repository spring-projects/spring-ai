/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.milvus;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import io.milvus.client.MilvusServiceClient;
import io.milvus.param.ConnectParam;
import io.milvus.param.IndexType;
import io.milvus.param.MetricType;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.milvus.MilvusContainer;

import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.ai.embedding.TokenCountBatchingStrategy;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * Integration tests for filtered similarity search using a custom metadata field name.
 *
 * @author Taewoong Kim
 * @author Soby Chacko
 */
@Testcontainers
class MilvusVectorStoreCustomMetadataFieldFilterIT {

	@Container
	private static final MilvusContainer milvusContainer = new MilvusContainer(MilvusImage.DEFAULT_IMAGE)
		.withEnv("DEPLOY_MODE", "STANDALONE");

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withUserConfiguration(TestApplication.class);

	@Test
	void shouldCheckQueryEmbeddingAgainstExistingCollectionWithoutCallingModel() {
		this.contextRunner.run(context -> {
			EmbeddingModel model = mock(EmbeddingModel.class);
			MilvusVectorStore reader = MilvusVectorStore.builder(context.getBean(MilvusServiceClient.class), model)
				.collectionName("test_custom_metadata_filter")
				.metadataFieldName("meta")
				.build();

			assertThatIllegalArgumentException()
				.isThrownBy(() -> reader.similaritySearch(new float[] { 1, 2 }, SearchRequest.builder().build()))
				.withMessageContaining("dimension 2")
				.withMessageContaining("dimension 3");
			verifyNoInteractions(model);
		});
	}

	@Test
	void shouldFilterWithCustomMetadataFieldName() {
		this.contextRunner.run(context -> {
			MilvusVectorStore vectorStore = context.getBean(MilvusVectorStore.class);

			vectorStore.dropCollection();
			vectorStore.createCollection();

			Document matchingDocument = new Document("The World is Big and Salvation Lurks Around the Corner",
					Map.of("age", 35, "country", "NL"));
			Document filteredDocument = new Document("The World is Big and Salvation Lurks Around the Corner",
					Map.of("age", 20, "country", "BG"));
			vectorStore.add(List.of(matchingDocument, filteredDocument));

			SearchRequest request = SearchRequest.builder()
				.query("The World")
				.topK(5)
				.similarityThresholdAll()
				.filterExpression("age > 30")
				.build();

			List<Document> results = vectorStore.similaritySearch(request);
			assertThat(results).hasSize(1);
			assertThat(results.get(0).getId()).isEqualTo(matchingDocument.getId());

			List<Document> byVector = vectorStore.similaritySearch(new float[] { 0.1f, 0.2f, 0.3f }, request);
			assertThat(byVector).extracting(Document::getId).containsExactly(matchingDocument.getId());
			assertThat(byVector.get(0).getScore()).isEqualTo(results.get(0).getScore());

			SearchRequest withThreshold = SearchRequest.from(request).similarityThreshold(0.9).build();
			assertThat(vectorStore.similaritySearch(new float[] { 1, 0, 0 }, withThreshold)).isEmpty();
		});
	}

	@SpringBootConfiguration
	static class TestApplication {

		@Bean
		MilvusServiceClient milvusClient() {
			return new MilvusServiceClient(ConnectParam.newBuilder()
				.withAuthorization("minioadmin", "minioadmin")
				.withUri(milvusContainer.getEndpoint())
				.build());
		}

		@Bean
		EmbeddingModel embeddingModel() {
			return new FixedVectorEmbeddingModel();
		}

		@Bean
		MilvusVectorStore vectorStore(MilvusServiceClient milvusClient, EmbeddingModel embeddingModel) {
			return MilvusVectorStore.builder(milvusClient, embeddingModel)
				.collectionName("test_custom_metadata_filter")
				.databaseName(MilvusVectorStore.DEFAULT_DATABASE_NAME)
				.indexType(IndexType.IVF_FLAT)
				.metricType(MetricType.COSINE)
				.embeddingDimension(3)
				.metadataFieldName("meta")
				.batchingStrategy(new TokenCountBatchingStrategy())
				.initializeSchema(true)
				.build();
		}

	}

	static final class FixedVectorEmbeddingModel implements EmbeddingModel {

		@Override
		public float[] embed(Document document) {
			return embed(document.getText());
		}

		@Override
		public float[] embed(String text) {
			return new float[] { 0.1f, 0.2f, 0.3f };
		}

		@Override
		public EmbeddingResponse call(EmbeddingRequest request) {
			List<Embedding> embeddings = new ArrayList<>();
			for (int i = 0; i < request.getInstructions().size(); i++) {
				embeddings.add(new Embedding(new float[] { 0.1f, 0.2f, 0.3f }, i));
			}
			return new EmbeddingResponse(embeddings);
		}

		@Override
		public int dimensions() {
			return 3;
		}

	}

}
