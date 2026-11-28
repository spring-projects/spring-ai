/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.google.genai;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import com.google.genai.Client;
import com.google.genai.Models;
import com.google.genai.ResponseStream;
import com.google.genai.types.Candidate;
import com.google.genai.types.Content;
import com.google.genai.types.FinishReason;
import com.google.genai.types.FunctionCall;
import com.google.genai.types.GenerateContentResponse;
import com.google.genai.types.Part;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

import org.springframework.ai.chat.metadata.ChatGenerationMetadata;
import org.springframework.ai.chat.metadata.FinishReasonCategory;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.MessageAggregator;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.retry.RetryUtils;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

/**
 * Tests for the finish reason category that {@link GoogleGenAiChatModel} gives a
 * candidate.
 *
 * @author Christian Tzolov
 * @author Dimitar Proynov
 */
class GoogleGenAiFinishReasonCategoryTests {

	@Mock
	private Client client;

	private TestGoogleGenAiGeminiChatModel chatModel;

	@BeforeEach
	void setUp() {
		MockitoAnnotations.openMocks(this);
		GoogleGenAiChatOptions options = GoogleGenAiChatOptions.builder()
			.model(GoogleGenAiChatModel.ChatModel.GEMINI_2_5_FLASH)
			.build();
		this.chatModel = new TestGoogleGenAiGeminiChatModel(this.client, options, RetryUtils.DEFAULT_RETRY_TEMPLATE);
	}

	@ParameterizedTest
	@CsvSource({ "STOP, COMPLETED", "MAX_TOKENS, TRUNCATED", "SAFETY, FILTERED", "RECITATION, FILTERED",
			"BLOCKLIST, FILTERED", "PROHIBITED_CONTENT, FILTERED", "SPII, FILTERED", "IMAGE_SAFETY, FILTERED",
			"IMAGE_PROHIBITED_CONTENT, FILTERED", "IMAGE_RECITATION, FILTERED", "LANGUAGE, OTHER", "OTHER, OTHER",
			"MALFORMED_FUNCTION_CALL, OTHER", "UNEXPECTED_TOOL_CALL, OTHER", "TOO_MANY_TOOL_CALLS, OTHER",
			"NO_IMAGE, OTHER", "IMAGE_OTHER, OTHER", "FINISH_REASON_UNSPECIFIED, UNSPECIFIED" })
	void classifiesTheFinishReasonsOfTheApi(FinishReason.Known finishReason, FinishReasonCategory expected) {
		assertThat(GoogleGenAiChatModel.finishReasonCategory(new FinishReason(finishReason), false))
			.isEqualTo(expected);
	}

	@Test
	void aFinishReasonTheSdkDoesNotKnowIsOther() {
		assertThat(GoogleGenAiChatModel.finishReasonCategory(new FinishReason("SOMETHING_NEW"), false))
			.isEqualTo(FinishReasonCategory.OTHER);
	}

	@Test
	void aStopWithAToolCallIsAToolCall() {
		assertThat(GoogleGenAiChatModel.finishReasonCategory(new FinishReason(FinishReason.Known.STOP), true))
			.isEqualTo(FinishReasonCategory.TOOL_CALL);
	}

	@Test
	void aFilteredCandidateIsFiltered() {
		Candidate candidate = Candidate.builder().finishReason(new FinishReason(FinishReason.Known.SAFETY)).build();
		this.chatModel
			.setMockGenerateContentResponse(GenerateContentResponse.builder().candidates(List.of(candidate)).build());

		ChatResponse response = this.chatModel.call(new Prompt("Explain"));

		ChatGenerationMetadata metadata = response.getResult().getMetadata();
		assertThat(metadata.getFinishReason()).isEqualTo("SAFETY");
		assertThat(metadata.getFinishReasonCategory()).isEqualTo(FinishReasonCategory.FILTERED);
		assertThat(response.hasFinishReasonCategory(FinishReasonCategory.FILTERED)).isTrue();
	}

	@Test
	void anEmptyFilteredReplyIsToldFromAnEmptyAnswer() {
		this.chatModel.setMockGenerateContentResponse(chunk(FinishReason.Known.SAFETY));
		ChatResponse filtered = this.chatModel.call(new Prompt("Explain"));
		this.chatModel.setMockGenerateContentResponse(chunk(FinishReason.Known.STOP));
		ChatResponse completed = this.chatModel.call(new Prompt("Explain"));

		assertThat(filtered.getResult().getOutput().getText()).isEmpty();
		assertThat(completed.getResult().getOutput().getText()).isEmpty();
		assertThat(filtered.hasFinishReasonCategory(FinishReasonCategory.FILTERED)).isTrue();
		assertThat(completed.hasFinishReasonCategory(FinishReasonCategory.FILTERED)).isFalse();
	}

	@Test
	void aReplyThatAFilterCutShortIsFiltered() {
		this.chatModel.setMockGenerateContentResponse(chunk(FinishReason.Known.RECITATION, text("partial")));

		ChatResponse response = this.chatModel.call(new Prompt("Explain"));

		assertThat(response.getResult().getOutput().getText()).isEqualTo("partial");
		assertThat(response.getResult().getMetadata().getFinishReason()).isEqualTo("RECITATION");
		assertThat(response.hasFinishReasonCategory(FinishReasonCategory.FILTERED)).isTrue();
	}

	@Test
	void aCandidateWithoutAFinishReasonHasNoFinishReason() {
		Candidate candidate = Candidate.builder().build();

		ChatGenerationMetadata metadata = this.chatModel.responseCandidateToGeneration(candidate).get(0).getMetadata();

		assertThat(metadata.getFinishReason()).isNull();
		assertThat(metadata.getFinishReasonCategory()).isEqualTo(FinishReasonCategory.UNSPECIFIED);
	}

	@Test
	void aCandidateThatAsksForAToolIsAToolCall() {
		Part functionCall = Part.builder()
			.functionCall(FunctionCall.builder().name("weather").args(Map.of("city", "Paris")).build())
			.build();
		Candidate candidate = Candidate.builder()
			.content(Content.builder().role("model").parts(List.of(functionCall)).build())
			.finishReason(new FinishReason(FinishReason.Known.STOP))
			.build();

		ChatGenerationMetadata metadata = this.chatModel.responseCandidateToGeneration(candidate).get(0).getMetadata();

		assertThat(metadata.getFinishReason()).isEqualTo("STOP");
		assertThat(metadata.getFinishReasonCategory()).isEqualTo(FinishReasonCategory.TOOL_CALL);
	}

	// -- streaming --

	@Test
	void onlyTheStreamedChunkThatCarriesAFinishReasonHasOne() {
		givenStream(List.of(chunk(null, text("Hello ")), chunk(null, text("world")),
				chunk(FinishReason.Known.STOP, text(""))));

		AtomicReference<ChatResponse> aggregatedRef = new AtomicReference<>();
		List<ChatResponse> responses = new MessageAggregator()
			.aggregate(this.chatModel.stream(new Prompt("Hi")), aggregatedRef::set)
			.collectList()
			.block();

		assertThat(responses).hasSize(3);
		for (ChatResponse intermediate : responses.subList(0, 2)) {
			ChatGenerationMetadata metadata = intermediate.getResult().getMetadata();
			assertThat(metadata.getFinishReason()).isNull();
			assertThat(metadata.getFinishReasonCategory()).isEqualTo(FinishReasonCategory.UNSPECIFIED);
		}
		ChatGenerationMetadata last = responses.get(2).getResult().getMetadata();
		assertThat(last.getFinishReason()).isEqualTo("STOP");
		assertThat(last.getFinishReasonCategory()).isEqualTo(FinishReasonCategory.COMPLETED);
		ChatGenerationMetadata aggregated = aggregatedRef.get().getResult().getMetadata();
		assertThat(aggregated.getFinishReason()).isEqualTo("STOP");
		assertThat(aggregated.getFinishReasonCategory()).isEqualTo(FinishReasonCategory.COMPLETED);
	}

	@Test
	void aStreamedToolCallInTheChunkThatStopsIsAToolCall() {
		// Gemini 2.x sends the function call and the finish reason in the same chunk.
		givenStream(List.of(chunk(FinishReason.Known.STOP, functionCall())));

		AtomicReference<ChatResponse> aggregatedRef = new AtomicReference<>();
		new MessageAggregator().aggregate(this.chatModel.stream(new Prompt("Weather?")), aggregatedRef::set)
			.collectList()
			.block();

		assertThat(aggregatedRef.get().getResult().getOutput().hasToolCalls()).isTrue();
		ChatGenerationMetadata aggregated = aggregatedRef.get().getResult().getMetadata();
		assertThat(aggregated.getFinishReason()).isEqualTo("STOP");
		assertThat(aggregated.getFinishReasonCategory()).isEqualTo(FinishReasonCategory.TOOL_CALL);
	}

	@Test
	void aStreamThatAFilterStopsEndsWithAFilteredChunk() {
		givenStream(List.of(chunk(null, text("par")), chunk(FinishReason.Known.SAFETY, text("tial"))));

		AtomicReference<ChatResponse> aggregatedRef = new AtomicReference<>();
		List<ChatResponse> responses = new MessageAggregator()
			.aggregate(this.chatModel.stream(new Prompt("Explain")), aggregatedRef::set)
			.collectList()
			.block();

		assertThat(responses).hasSize(2);
		assertThat(responses.get(0).hasFinishReasonCategory(FinishReasonCategory.FILTERED)).isFalse();
		ChatGenerationMetadata last = responses.get(1).getResult().getMetadata();
		assertThat(last.getFinishReason()).isEqualTo("SAFETY");
		assertThat(last.getFinishReasonCategory()).isEqualTo(FinishReasonCategory.FILTERED);
		assertThat(aggregatedRef.get().getResult().getOutput().getText()).isEqualTo("partial");
		assertThat(aggregatedRef.get().hasFinishReasonCategory(FinishReasonCategory.FILTERED)).isTrue();
	}

	private static Part text(String text) {
		return Part.builder().text(text).build();
	}

	private static Part functionCall() {
		return Part.builder()
			.functionCall(FunctionCall.builder().id("call_1").name("weather").args(Map.of("city", "Paris")).build())
			.build();
	}

	private static GenerateContentResponse chunk(FinishReason.@Nullable Known finishReason, Part... parts) {
		Candidate.Builder candidate = Candidate.builder()
			.content(Content.builder().role("model").parts(List.of(parts)).build());
		if (finishReason != null) {
			candidate.finishReason(new FinishReason(finishReason));
		}
		return GenerateContentResponse.builder().responseId("resp_1").candidates(List.of(candidate.build())).build();
	}

	@SuppressWarnings("unchecked")
	private void givenStream(List<GenerateContentResponse> chunks) {
		Models models = Mockito.mock(Models.class);
		ReflectionTestUtils.setField(this.client, "models", models);
		ResponseStream<GenerateContentResponse> stream = Mockito.mock(ResponseStream.class);
		given(stream.iterator()).willReturn(chunks.iterator());
		given(stream.spliterator()).willCallRealMethod();
		given(models.generateContentStream(any(String.class), any(List.class), any())).willReturn(stream);
	}

}
