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

import java.lang.reflect.Field;
import java.util.List;

import com.google.genai.Client;
import com.google.genai.Models;
import com.google.genai.types.ContentEmbedding;
import com.google.genai.types.ContentEmbeddingStatistics;
import com.google.genai.types.EmbedContentConfig;
import com.google.genai.types.EmbedContentResponse;
import com.google.genai.types.UsageMetadata;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.ai.google.genai.embedding.GoogleGenAiEmbeddingConnectionDetails;
import org.springframework.ai.retry.RetryUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

/**
 * Tests the token usage that {@link GoogleGenAiTextEmbeddingModel} reports, which the API
 * gives in one of two places depending on the endpoint that serves the model.
 *
 * @author Christian Tzolov
 */
class GoogleGenAiTextEmbeddingUsageTests {

	private final Models models = mock(Models.class);

	private GoogleGenAiTextEmbeddingModel embeddingModel;

	@BeforeEach
	void setUp() throws Exception {
		// 'models' is a public final field of the client, so it is set on the mock.
		Client client = mock(Client.class);
		Field modelsField = Client.class.getDeclaredField("models");
		modelsField.setAccessible(true);
		modelsField.set(client, this.models);

		this.embeddingModel = new GoogleGenAiTextEmbeddingModel(
				GoogleGenAiEmbeddingConnectionDetails.builder().genAiClient(client).build(),
				GoogleGenAiTextEmbeddingOptions.builder().model("gemini-embedding-001").build(),
				RetryUtils.SHORT_RETRY_TEMPLATE);
	}

	@Test
	void sumsTheStatisticsOfTheEmbeddings() {
		given(this.models.embedContent(anyString(), any(List.class), any(EmbedContentConfig.class)))
			.willReturn(EmbedContentResponse.builder()
				.embeddings(List.of(embedding(2f), embedding(3f)))
				// The statistics win when the API reports both.
				.usageMetadata(UsageMetadata.builder().promptTokenCount(99).build())
				.build());

		EmbeddingResponse response = this.embeddingModel.call(new EmbeddingRequest(List.of("one", "two"), null));

		assertThat(response.getResults()).hasSize(2);
		assertThat(response.getMetadata().getUsage().getTotalTokens()).isEqualTo(5);
		assertThat(response.getMetadata().getUsage().getPromptTokens()).isEqualTo(5);
		assertThat(response.getMetadata().getUsage().getCompletionTokens()).isZero();
	}

	@Test
	void fallsBackOnTheUsageOfTheRequest() {
		given(this.models.embedContent(anyString(), any(List.class), any(EmbedContentConfig.class)))
			.willReturn(EmbedContentResponse.builder()
				.embeddings(List.of(embedding(null), embedding(null)))
				.usageMetadata(UsageMetadata.builder().promptTokenCount(7).build())
				.build());

		EmbeddingResponse response = this.embeddingModel.call(new EmbeddingRequest(List.of("one", "two"), null));

		assertThat(response.getMetadata().getUsage().getTotalTokens()).isEqualTo(7);
		assertThat(response.getMetadata().getUsage().getPromptTokens()).isEqualTo(7);
		assertThat(response.getMetadata().getUsage().getCompletionTokens()).isZero();
	}

	@Test
	void reportsNoTokensWhenTheApiReportsNone() {
		given(this.models.embedContent(anyString(), any(List.class), any(EmbedContentConfig.class)))
			.willReturn(EmbedContentResponse.builder().embeddings(List.of(embedding(null))).build());

		EmbeddingResponse response = this.embeddingModel.call(new EmbeddingRequest(List.of("one"), null));

		assertThat(response.getMetadata().getUsage().getTotalTokens()).isZero();
		assertThat(response.getMetadata().getUsage().getPromptTokens()).isZero();
	}

	private static ContentEmbedding embedding(Float tokenCount) {
		ContentEmbedding.Builder builder = ContentEmbedding.builder().values(List.of(0.1f, 0.2f));
		if (tokenCount != null) {
			builder.statistics(ContentEmbeddingStatistics.builder().tokenCount(tokenCount).build());
		}
		return builder.build();
	}

}
