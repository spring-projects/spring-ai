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

package org.springframework.ai.google.genai;

import java.time.Duration;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import com.google.genai.Client;
import com.google.genai.Models;
import com.google.genai.ResponseStream;
import com.google.genai.types.Candidate;
import com.google.genai.types.Content;
import com.google.genai.types.GenerateContentResponse;
import com.google.genai.types.Part;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationHandler;
import io.micrometer.observation.contextpropagation.ObservationThreadLocalAccessor;
import io.micrometer.observation.tck.TestObservationRegistry;
import io.micrometer.observation.tck.TestObservationRegistryAssert;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.observation.DefaultChatModelObservationConvention;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.google.genai.common.GoogleGenAiThinkingLevel;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * Observation lifecycle tests for {@link GoogleGenAiChatModel#stream(Prompt)}.
 */
@ExtendWith(MockitoExtension.class)
class GoogleGenAiChatModelStreamObservationTests {

	@Mock
	private Client genAiClient;

	private Models models;

	private TestObservationRegistry observationRegistry;

	private AtomicInteger stopCount;

	private GoogleGenAiChatModel chatModel;

	@BeforeEach
	void setUp() {
		this.models = Mockito.mock(Models.class);
		ReflectionTestUtils.setField(this.genAiClient, "models", this.models);
		this.observationRegistry = TestObservationRegistry.create();
		this.stopCount = new AtomicInteger();
		this.observationRegistry.observationConfig().observationHandler(new ObservationHandler<>() {
			@Override
			public void onStop(Observation.Context context) {
				if (DefaultChatModelObservationConvention.DEFAULT_NAME.equals(context.getName())) {
					GoogleGenAiChatModelStreamObservationTests.this.stopCount.incrementAndGet();
				}
			}

			@Override
			public boolean supportsContext(Observation.Context context) {
				return true;
			}
		});
		this.chatModel = GoogleGenAiChatModel.builder()
			.genAiClient(this.genAiClient)
			.options(GoogleGenAiChatOptions.builder().model(GoogleGenAiChatModel.ChatModel.GEMINI_2_5_FLASH).build())
			.observationRegistry(this.observationRegistry)
			.build();
	}

	@Test
	void streamStopsObservationWithErrorWhenGenerateContentStreamFails() {
		IllegalStateException upstream = new IllegalStateException("upstream failure");
		given(this.models.generateContentStream(any(String.class), anyList(), any())).willThrow(upstream);

		assertThatThrownBy(() -> this.chatModel.stream(new Prompt("Hello")).collectList().block(Duration.ofSeconds(5)))
			.isExactlyInstanceOf(RuntimeException.class)
			.hasMessage("Failed to generate content")
			.hasCause(upstream);

		TestObservationRegistryAssert.assertThat(this.observationRegistry)
			.doesNotHaveAnyRemainingCurrentObservation()
			.hasObservationWithNameEqualTo(DefaultChatModelObservationConvention.DEFAULT_NAME)
			.that()
			.hasBeenStarted()
			.hasBeenStopped()
			.hasError()
			.satisfies(context -> assertThat(context.getError()).isExactlyInstanceOf(RuntimeException.class)
				.hasMessage("Failed to generate content")
				.hasCause(upstream));
		assertThat(this.stopCount.get()).isEqualTo(1);
	}

	@Test
	void streamStopsObservationWithOriginalErrorWhenCreateGeminiRequestFails() {
		Prompt invalidPrompt = new Prompt("Hello",
				GoogleGenAiChatOptions.builder()
					.model("gemini-3-pro-preview")
					.thinkingLevel(GoogleGenAiThinkingLevel.MINIMAL)
					.build());

		assertThatThrownBy(() -> this.chatModel.stream(invalidPrompt).collectList().block(Duration.ofSeconds(5)))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("MINIMAL")
			.hasMessageContaining("not supported");

		verifyNoInteractions(this.models);
		TestObservationRegistryAssert.assertThat(this.observationRegistry)
			.doesNotHaveAnyRemainingCurrentObservation()
			.hasObservationWithNameEqualTo(DefaultChatModelObservationConvention.DEFAULT_NAME)
			.that()
			.hasBeenStarted()
			.hasBeenStopped()
			.hasError()
			.satisfies(context -> assertThat(context.getError()).isInstanceOf(IllegalArgumentException.class));
		assertThat(this.stopCount.get()).isEqualTo(1);
	}

	@Test
	@SuppressWarnings("unchecked")
	void streamStopsObservationNormallyOnSuccess() {
		ResponseStream<GenerateContentResponse> responseStream = Mockito.mock(ResponseStream.class);
		List<GenerateContentResponse> chunks = List.of(textResponse("Hello "), textResponse("world"));
		given(responseStream.iterator()).willReturn(chunks.iterator());
		given(responseStream.spliterator()).willCallRealMethod();
		given(this.models.generateContentStream(any(String.class), anyList(), any())).willReturn(responseStream);

		List<ChatResponse> responses = this.chatModel.stream(new Prompt("Hi"))
			.collectList()
			.block(Duration.ofSeconds(5));

		assertThat(responses).hasSize(2);
		TestObservationRegistryAssert.assertThat(this.observationRegistry)
			.doesNotHaveAnyRemainingCurrentObservation()
			.hasObservationWithNameEqualTo(DefaultChatModelObservationConvention.DEFAULT_NAME)
			.that()
			.hasBeenStarted()
			.hasBeenStopped()
			.doesNotHaveError();
		assertThat(this.stopCount.get()).isEqualTo(1);
	}

	@Test
	@SuppressWarnings("unchecked")
	void streamStopsObservationWithErrorWhenMidStreamIterationFails() {
		IllegalStateException streamFailure = new IllegalStateException("stream broken");
		ResponseStream<GenerateContentResponse> responseStream = Mockito.mock(ResponseStream.class);
		Iterator<GenerateContentResponse> failingIterator = new Iterator<>() {
			private boolean first = true;

			@Override
			public boolean hasNext() {
				return true;
			}

			@Override
			public GenerateContentResponse next() {
				if (this.first) {
					this.first = false;
					return textResponse("partial");
				}
				throw streamFailure;
			}
		};
		given(responseStream.iterator()).willReturn(failingIterator);
		given(responseStream.spliterator()).willCallRealMethod();
		given(this.models.generateContentStream(any(String.class), anyList(), any())).willReturn(responseStream);

		assertThatThrownBy(() -> this.chatModel.stream(new Prompt("Hi")).collectList().block(Duration.ofSeconds(5)))
			.isSameAs(streamFailure);

		TestObservationRegistryAssert.assertThat(this.observationRegistry)
			.doesNotHaveAnyRemainingCurrentObservation()
			.hasObservationWithNameEqualTo(DefaultChatModelObservationConvention.DEFAULT_NAME)
			.that()
			.hasBeenStarted()
			.hasBeenStopped()
			.hasError()
			.satisfies(context -> assertThat(context.getError()).isSameAs(streamFailure));
		assertThat(this.stopCount.get()).isEqualTo(1);
	}

	@Test
	void streamPreservesParentObservationWhenOpenFails() {
		IllegalStateException upstream = new IllegalStateException("upstream failure");
		given(this.models.generateContentStream(any(String.class), anyList(), any())).willThrow(upstream);

		Observation parent = Observation.start("parent.operation", this.observationRegistry);
		try {
			assertThatThrownBy(() -> this.chatModel.stream(new Prompt("Hello"))
				.contextWrite(ctx -> ctx.put(ObservationThreadLocalAccessor.KEY, parent))
				.collectList()
				.block(Duration.ofSeconds(5))).isExactlyInstanceOf(RuntimeException.class)
				.hasMessage("Failed to generate content")
				.hasCause(upstream);
		}
		finally {
			parent.stop();
		}

		TestObservationRegistryAssert.assertThat(this.observationRegistry)
			.doesNotHaveAnyRemainingCurrentObservation()
			.hasObservationWithNameEqualTo(DefaultChatModelObservationConvention.DEFAULT_NAME)
			.that()
			.hasBeenStarted()
			.hasBeenStopped()
			.hasError()
			.hasParentObservationContextMatching(ctx -> "parent.operation".equals(ctx.getName()),
					"parent observation 'parent.operation'");
		assertThat(this.stopCount.get()).isEqualTo(1);
	}

	@Test
	void streamStopsObservationWithOriginalErrorWhenGenerateContentStreamThrowsError() {
		AssertionError upstream = new AssertionError("fatal sdk assertion");
		given(this.models.generateContentStream(any(String.class), anyList(), any())).willThrow(upstream);

		AtomicReference<Throwable> emittedError = new AtomicReference<>();
		this.chatModel.stream(new Prompt("Hello")).subscribe(ignored -> {
		}, emittedError::set);
		assertThat(emittedError.get()).isSameAs(upstream);

		TestObservationRegistryAssert.assertThat(this.observationRegistry)
			.doesNotHaveAnyRemainingCurrentObservation()
			.hasObservationWithNameEqualTo(DefaultChatModelObservationConvention.DEFAULT_NAME)
			.that()
			.hasBeenStarted()
			.hasBeenStopped()
			.hasError()
			.satisfies(context -> assertThat(context.getError()).isSameAs(upstream));
		assertThat(this.stopCount.get()).isEqualTo(1);
	}

	@Test
	@SuppressWarnings("unchecked")
	void streamStopsObservationNormallyWhenCancelledEarly() {
		ResponseStream<GenerateContentResponse> responseStream = Mockito.mock(ResponseStream.class);
		List<GenerateContentResponse> chunks = List.of(textResponse("Hello "), textResponse("world"));
		given(responseStream.iterator()).willReturn(chunks.iterator());
		given(responseStream.spliterator()).willCallRealMethod();
		given(this.models.generateContentStream(any(String.class), anyList(), any())).willReturn(responseStream);

		List<ChatResponse> responses = this.chatModel.stream(new Prompt("Hi"))
			.take(1)
			.collectList()
			.block(Duration.ofSeconds(5));

		assertThat(responses).hasSize(1);
		TestObservationRegistryAssert.assertThat(this.observationRegistry)
			.doesNotHaveAnyRemainingCurrentObservation()
			.hasObservationWithNameEqualTo(DefaultChatModelObservationConvention.DEFAULT_NAME)
			.that()
			.hasBeenStarted()
			.hasBeenStopped()
			.doesNotHaveError();
		assertThat(this.stopCount.get()).isEqualTo(1);
	}

	private static GenerateContentResponse textResponse(String text) {
		Part part = Part.builder().text(text).build();
		Content content = Content.builder().parts(List.of(part)).build();
		Candidate candidate = Candidate.builder().content(content).build();
		return GenerateContentResponse.builder().candidates(List.of(candidate)).modelVersion("v1").build();
	}

}
