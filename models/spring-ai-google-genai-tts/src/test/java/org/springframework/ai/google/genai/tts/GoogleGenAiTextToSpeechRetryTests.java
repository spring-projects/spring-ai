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

package org.springframework.ai.google.genai.tts;

import java.util.List;

import com.google.genai.Client;
import com.google.genai.Models;
import com.google.genai.errors.ClientException;
import com.google.genai.errors.ServerException;
import com.google.genai.types.Blob;
import com.google.genai.types.Candidate;
import com.google.genai.types.Content;
import com.google.genai.types.GenerateContentConfig;
import com.google.genai.types.GenerateContentResponse;
import com.google.genai.types.Part;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.ai.audio.tts.TextToSpeechPrompt;
import org.springframework.ai.audio.tts.TextToSpeechResponse;
import org.springframework.ai.retry.NonTransientAiException;
import org.springframework.ai.retry.RetryUtils;
import org.springframework.core.retry.RetryListener;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.core.retry.Retryable;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * Retry tests for {@link GoogleGenAiTextToSpeechModel}. The errors of the Google GenAI
 * SDK are mapped to the Spring AI exceptions the retry template acts on.
 *
 * @author Olivier Le Quellec
 */
@ExtendWith(MockitoExtension.class)
class GoogleGenAiTextToSpeechRetryTests {

	private static final byte[] AUDIO = new byte[] { 1, 2, 3, 4 };

	private TestRetryListener retryListener;

	private RetryTemplate retryTemplate;

	@Mock
	private Models mockModels;

	private GoogleGenAiTextToSpeechModel speechModel;

	private GoogleGenAiAudioSpeechOptions options;

	@BeforeEach
	void setUp() {
		this.retryTemplate = RetryUtils.SHORT_RETRY_TEMPLATE;
		this.retryListener = new TestRetryListener();
		this.retryTemplate.setRetryListener(this.retryListener);

		Client client = mock(Client.class);
		ReflectionTestUtils.setField(client, "models", this.mockModels);
		GoogleGenAiTextToSpeechConnectionDetails connectionDetails = GoogleGenAiTextToSpeechConnectionDetails.builder()
			.projectId("my-project")
			.genAiClient(client)
			.build();

		this.options = GoogleGenAiAudioSpeechOptions.builder()
			.model(GoogleGenAiAudioSpeechOptions.DEFAULT_MODEL)
			.voiceName(GoogleGenAiAudioSpeechOptions.DEFAULT_VOICE)
			.build();
		this.speechModel = new GoogleGenAiTextToSpeechModel(connectionDetails, this.options, this.retryTemplate);
	}

	@Test
	void sdkServerErrorIsRetried() {
		given(this.mockModels.generateContent(anyString(), any(Content.class), any(GenerateContentConfig.class)))
			.willThrow(new ServerException(503, "UNAVAILABLE", "The model is overloaded"))
			.willReturn(audioResponse());

		TextToSpeechResponse response = this.speechModel.call(new TextToSpeechPrompt("Hello", this.options));

		assertThat(response.getResult().getOutput()).isNotEmpty();
		assertThat(this.retryListener.onSuccessRetryCount).isEqualTo(1);
		verify(this.mockModels, times(2)).generateContent(anyString(), any(Content.class),
				any(GenerateContentConfig.class));
	}

	@Test
	void sdkRateLimitErrorIsRetried() {
		given(this.mockModels.generateContent(anyString(), any(Content.class), any(GenerateContentConfig.class)))
			.willThrow(new ClientException(429, "RESOURCE_EXHAUSTED", "Too many requests"))
			.willReturn(audioResponse());

		TextToSpeechResponse response = this.speechModel.call(new TextToSpeechPrompt("Hello", this.options));

		assertThat(response.getResult().getOutput()).isNotEmpty();
		verify(this.mockModels, times(2)).generateContent(anyString(), any(Content.class),
				any(GenerateContentConfig.class));
	}

	@Test
	void sdkClientErrorIsNotRetried() {
		given(this.mockModels.generateContent(anyString(), any(Content.class), any(GenerateContentConfig.class)))
			.willThrow(new ClientException(400, "INVALID_ARGUMENT", "The text is not supported"));

		assertThatThrownBy(() -> this.speechModel.call(new TextToSpeechPrompt("Hello", this.options)))
			.isInstanceOf(NonTransientAiException.class)
			.hasMessageContaining("400")
			.hasCauseInstanceOf(ClientException.class);

		verify(this.mockModels, times(1)).generateContent(anyString(), any(Content.class),
				any(GenerateContentConfig.class));
	}

	private static GenerateContentResponse audioResponse() {
		return GenerateContentResponse.builder()
			.candidates(List.of(Candidate.builder()
				.content(Content.builder()
					.parts(Part.builder().inlineData(Blob.builder().data(AUDIO).mimeType("audio/L16").build()).build())
					.build())
				.build()))
			.build();
	}

	private static class TestRetryListener implements RetryListener {

		int onErrorRetryCount = 0;

		int onSuccessRetryCount = 0;

		@Override
		public void beforeRetry(final @Nullable RetryPolicy retryPolicy, final @Nullable Retryable<?> retryable) {
			// Count each retry attempt
			this.onErrorRetryCount++;
		}

		@Override
		public void onRetrySuccess(final @Nullable RetryPolicy retryPolicy, final @Nullable Retryable<?> retryable,
				final @Nullable Object result) {
			// Count successful retries - we increment when we succeed after a failure
			this.onSuccessRetryCount++;
		}

	}

}
