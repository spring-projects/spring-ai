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
import com.google.genai.types.EmbedContentConfig;
import com.google.genai.types.EmbedContentResponse;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

import org.springframework.ai.embedding.EmbeddingOptions;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.google.genai.embedding.GoogleGenAiEmbeddingConnectionDetails;
import org.springframework.ai.google.genai.text.GoogleGenAiTextEmbeddingOptions.TaskType;
import org.springframework.ai.retry.RetryUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

/**
 * Tests the options that {@link GoogleGenAiTextEmbeddingModel} sends to the API with a
 * request.
 *
 * @author Christian Tzolov
 */
class GoogleGenAiTextEmbeddingConfigTests {

	private final Models models = mock(Models.class);

	private final Client client = mock(Client.class);

	@BeforeEach
	void setUp() throws Exception {
		// 'models' is a public final field of the client, so it is set on the mock.
		Field modelsField = Client.class.getDeclaredField("models");
		modelsField.setAccessible(true);
		modelsField.set(this.client, this.models);

		given(this.models.embedContent(anyString(), any(List.class), any(EmbedContentConfig.class)))
			.willReturn(EmbedContentResponse.builder()
				.embeddings(List.of(ContentEmbedding.builder().values(List.of(0.1f, 0.2f)).build()))
				.build());
	}

	@Test
	void sendsNoTaskTypeTitleOrTruncationUnlessSet() {
		assertThat(GoogleGenAiTextEmbeddingOptions.builder().build().getTaskType()).isNull();

		EmbedContentConfig config = sentConfig(GoogleGenAiTextEmbeddingOptions.builder().build(), null);

		assertThat(config.taskType()).isEmpty();
		assertThat(config.title()).isEmpty();
		assertThat(config.autoTruncate()).isEmpty();
	}

	@Test
	void sendsTheTaskTypeAndTheTitle() {
		EmbedContentConfig config = sentConfig(GoogleGenAiTextEmbeddingOptions.builder()
			.taskType(TaskType.RETRIEVAL_DOCUMENT)
			.title("Product Documentation")
			.build(), null);

		assertThat(config.taskType()).contains("RETRIEVAL_DOCUMENT");
		assertThat(config.title()).contains("Product Documentation");
	}

	@Test
	void requestOptionsWithoutTaskTypeKeepTheOneOfTheModel() {
		GoogleGenAiTextEmbeddingOptions modelOptions = GoogleGenAiTextEmbeddingOptions.builder()
			.taskType(TaskType.RETRIEVAL_QUERY)
			.build();

		EmbedContentConfig config = sentConfig(modelOptions,
				GoogleGenAiTextEmbeddingOptions.builder().dimensions(256).build());

		assertThat(config.taskType()).contains("RETRIEVAL_QUERY");
		assertThat(config.outputDimensionality()).contains(256);
	}

	@Test
	void requestOptionsOverrideTheTaskTypeOfTheModel() {
		GoogleGenAiTextEmbeddingOptions modelOptions = GoogleGenAiTextEmbeddingOptions.builder()
			.taskType(TaskType.RETRIEVAL_QUERY)
			.build();

		EmbedContentConfig config = sentConfig(modelOptions,
				GoogleGenAiTextEmbeddingOptions.builder().taskType(TaskType.CLASSIFICATION).build());

		assertThat(config.taskType()).contains("CLASSIFICATION");
	}

	@Test
	void sendsTheTruncationToVertexAi() {
		given(this.client.vertexAI()).willReturn(true);

		EmbedContentConfig config = sentConfig(GoogleGenAiTextEmbeddingOptions.builder().autoTruncate(false).build(),
				null);

		assertThat(config.autoTruncate()).contains(false);
	}

	@Test
	void sendsNoTruncationToTheGeminiDeveloperApi() {
		// The SDK rejects the option for the Gemini Developer API.
		EmbedContentConfig config = sentConfig(GoogleGenAiTextEmbeddingOptions.builder().autoTruncate(true).build(),
				null);

		assertThat(config.autoTruncate()).isEmpty();
	}

	@Test
	void requestTaskTypeDropsTheTitleOfTheModel() {
		GoogleGenAiTextEmbeddingOptions modelOptions = GoogleGenAiTextEmbeddingOptions.builder()
			.taskType(TaskType.RETRIEVAL_DOCUMENT)
			.title("Product Documentation")
			.build();

		EmbedContentConfig config = sentConfig(modelOptions,
				GoogleGenAiTextEmbeddingOptions.builder().taskType(TaskType.RETRIEVAL_QUERY).build());

		assertThat(config.taskType()).contains("RETRIEVAL_QUERY");
		assertThat(config.title()).isEmpty();
	}

	@Test
	void requestWithoutTaskTypeKeepsTheTitleOfTheModel() {
		GoogleGenAiTextEmbeddingOptions modelOptions = GoogleGenAiTextEmbeddingOptions.builder()
			.taskType(TaskType.RETRIEVAL_DOCUMENT)
			.title("Product Documentation")
			.build();

		EmbedContentConfig config = sentConfig(modelOptions,
				GoogleGenAiTextEmbeddingOptions.builder().dimensions(256).build());

		assertThat(config.taskType()).contains("RETRIEVAL_DOCUMENT");
		assertThat(config.title()).contains("Product Documentation");
	}

	@ParameterizedTest
	@ValueSource(strings = { "gemini-embedding-2", "gemini-embedding-2-preview", "models/gemini-embedding-2" })
	void sendsNoTaskTypeOrTitleToGeminiEmbedding2(String model) {
		GoogleGenAiTextEmbeddingOptions modelOptions = GoogleGenAiTextEmbeddingOptions.builder()
			.taskType(TaskType.RETRIEVAL_DOCUMENT)
			.title("Product Documentation")
			.build();

		EmbedContentConfig config = sentConfig(modelOptions,
				GoogleGenAiTextEmbeddingOptions.builder().model(model).dimensions(768).build());

		assertThat(config.taskType()).isEmpty();
		assertThat(config.title()).isEmpty();
		assertThat(config.outputDimensionality()).contains(768);
	}

	@Test
	void sendsTheTaskTypeToAModelWithASimilarName() {
		EmbedContentConfig config = sentConfig(
				GoogleGenAiTextEmbeddingOptions.builder().taskType(TaskType.RETRIEVAL_QUERY).build(),
				GoogleGenAiTextEmbeddingOptions.builder().model("gemini-embedding-20").build());

		assertThat(config.taskType()).contains("RETRIEVAL_QUERY");
	}

	@Test
	void genericRequestOptionsKeepTheOptionsOfTheModel() {
		given(this.client.vertexAI()).willReturn(true);
		GoogleGenAiTextEmbeddingModel embeddingModel = embeddingModel(GoogleGenAiTextEmbeddingOptions.builder()
			.taskType(TaskType.RETRIEVAL_DOCUMENT)
			.title("Product Documentation")
			.autoTruncate(false)
			.build());

		// What embed(String) and a vector store send.
		embeddingModel.call(new EmbeddingRequest(List.of("text"), EmbeddingOptions.builder().dimensions(256).build()));

		ArgumentCaptor<EmbedContentConfig> config = ArgumentCaptor.forClass(EmbedContentConfig.class);
		then(this.models).should().embedContent(anyString(), any(List.class), config.capture());
		assertThat(config.getValue().taskType()).contains("RETRIEVAL_DOCUMENT");
		assertThat(config.getValue().title()).contains("Product Documentation");
		assertThat(config.getValue().autoTruncate()).contains(false);
		assertThat(config.getValue().outputDimensionality()).contains(256);
	}

	@Test
	void reportsTheDimensionsThatTheOptionsAskFor() {
		GoogleGenAiTextEmbeddingModel embeddingModel = embeddingModel(GoogleGenAiTextEmbeddingOptions.builder()
			.model(GoogleGenAiTextEmbeddingModelName.GEMINI_EMBEDDING_2)
			.dimensions(768)
			.build());

		assertThat(embeddingModel.dimensions()).isEqualTo(768);
		then(this.models).should(never()).embedContent(anyString(), any(List.class), any(EmbedContentConfig.class));
	}

	@Test
	void measuresTheDimensionsOfAnUnknownModel() {
		GoogleGenAiTextEmbeddingModel embeddingModel = embeddingModel(
				GoogleGenAiTextEmbeddingOptions.builder().model("some-embedding-model").build());

		// The stubbed embedding has two values.
		assertThat(embeddingModel.dimensions()).isEqualTo(2);
	}

	@Test
	void knowsTheDimensionsOfGeminiEmbedding2() {
		GoogleGenAiTextEmbeddingModel embeddingModel = embeddingModel(GoogleGenAiTextEmbeddingOptions.builder()
			.model(GoogleGenAiTextEmbeddingModelName.GEMINI_EMBEDDING_2)
			.build());

		assertThat(embeddingModel.dimensions()).isEqualTo(3072);
		then(this.models).should(never()).embedContent(anyString(), any(List.class), any(EmbedContentConfig.class));
	}

	private EmbedContentConfig sentConfig(GoogleGenAiTextEmbeddingOptions modelOptions,
			@Nullable GoogleGenAiTextEmbeddingOptions requestOptions) {
		embeddingModel(modelOptions).call(new EmbeddingRequest(List.of("text"), requestOptions));

		ArgumentCaptor<EmbedContentConfig> config = ArgumentCaptor.forClass(EmbedContentConfig.class);
		then(this.models).should().embedContent(anyString(), any(List.class), config.capture());
		return config.getValue();
	}

	private GoogleGenAiTextEmbeddingModel embeddingModel(GoogleGenAiTextEmbeddingOptions options) {
		return new GoogleGenAiTextEmbeddingModel(
				GoogleGenAiEmbeddingConnectionDetails.builder().genAiClient(this.client).build(), options,
				RetryUtils.SHORT_RETRY_TEMPLATE);
	}

}
