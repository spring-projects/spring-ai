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

package org.springframework.ai.openai;

import java.util.List;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.openai.core.ObjectMappers;
import com.openai.models.chat.completions.ChatCompletion;
import com.openai.models.chat.completions.ChatCompletionChunk;
import com.openai.models.chat.completions.ChatCompletionMessage;
import org.junit.jupiter.api.Test;

import org.springframework.util.StringUtils;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link OpenAiChatModel.ChunkMerger}, covering web search annotations in
 * streamed responses. The OpenAI SDK models 'annotations' on
 * {@link ChatCompletionMessage} but not on the streamed delta, so they arrive as a delta
 * additional property and must be carried over.
 *
 * @author Sahil Agrawal
 */
class OpenAiChatModelWebSearchAnnotationsTests {

	@Test // gh-4809
	void chunkToChatCompletionCarriesOverWebSearchAnnotations() {
		ChatCompletion completion = OpenAiChatModel.ChunkMerger.chunkToChatCompletion(chunkWithAnnotations());

		List<ChatCompletionMessage.Annotation> annotations = completion.choices()
			.get(0)
			.message()
			.annotations()
			.orElseThrow();

		assertThat(annotations).hasSize(1);
		assertThat(annotations.get(0).urlCitation().url()).isEqualTo("https://openai.com/index/chatgpt/");
	}

	@Test // gh-4809
	void mergeChunksKeepsWebSearchAnnotationsFromLaterChunks() {
		ChatCompletionChunk toolCallDelta = chunkFromJson("""
				{
					"id": "chatcmpl-test",
					"created": 1777799928,
					"model": "gpt-4o-search-preview",
					"choices": [
						{
							"index": 0,
							"delta": {
								"tool_calls": [
									{
										"index": 0,
										"id": "call_1",
										"type": "function",
										"function": { "name": "get_weather", "arguments": "" }
									}
								]
							},
							"finish_reason": null
						}
					]
				}
				""");
		ChatCompletionChunk finishChunk = chunkFromJson("""
				{
					"id": "chatcmpl-test",
					"created": 1777799928,
					"model": "gpt-4o-search-preview",
					"choices": [
						{
							"index": 0,
							"delta": {},
							"finish_reason": "tool_calls"
						}
					]
				}
				""");

		ChatCompletionChunk merged = OpenAiChatModel.ChunkMerger
			.mergeChunks(List.of(toolCallDelta, chunkWithAnnotations(), finishChunk));

		List<ChatCompletionMessage.Annotation> annotations = merged.choices()
			.get(0)
			.delta()
			._additionalProperties()
			.get("annotations")
			.convert(new TypeReference<List<ChatCompletionMessage.Annotation>>() {
			});

		assertThat(annotations).hasSize(1);
		assertThat(annotations.get(0).urlCitation().url()).isEqualTo("https://openai.com/index/chatgpt/");
	}

	@Test // gh-4809
	void mergeMultipleAnnotatedChunksAccumulatesAnnotations() {
		ChatCompletionChunk annotations1 = chunkFromJson("""
				{
					"id": "chatcmpl-test",
					"created": 1777799928,
					"model": "gpt-4o-search-preview",
					"choices": [
						{
							"index": 0,
							"delta": {
								"content": "First source: ",
								"annotations": [
									{
										"type": "url_citation",
										"url_citation": {
											"url": "https://example.com/doc1",
											"title": "Doc 1",
											"start_index": 0,
											"end_index": 13
										}
									}
								]
							},
							"finish_reason": null
						}
					]
				}
				""");
		ChatCompletionChunk annotations2 = chunkFromJson("""
				{
					"id": "chatcmpl-test",
					"created": 1777799928,
					"model": "gpt-4o-search-preview",
					"choices": [
						{
							"index": 0,
							"delta": {
								"content": "Second source: ",
								"annotations": [
									{
										"type": "url_citation",
										"url_citation": {
											"url": "https://example.com/doc2",
											"title": "Doc 2",
											"start_index": 0,
											"end_index": 14
										}
									}
								]
							},
							"finish_reason": null
						}
					]
				}
				""");
		ChatCompletionChunk finishChunk = chunkFromJson("""
				{
					"id": "chatcmpl-test",
					"created": 1777799928,
					"model": "gpt-4o-search-preview",
					"choices": [
						{
							"index": 0,
							"delta": {},
							"finish_reason": "stop"
						}
					]
				}
				""");

		ChatCompletionChunk merged = OpenAiChatModel.ChunkMerger
			.mergeChunks(List.of(annotations1, annotations2, finishChunk));

		List<ChatCompletionMessage.Annotation> annotations = merged.choices()
			.get(0)
			.delta()
			._additionalProperties()
			.get("annotations")
			.convert(new TypeReference<List<ChatCompletionMessage.Annotation>>() {
			});

		// Both annotations should be preserved (accumulated, not replaced)
		assertThat(annotations).hasSize(2);
		assertThat(annotations.get(0).urlCitation().url()).isEqualTo("https://example.com/doc1");
		assertThat(annotations.get(1).urlCitation().url()).isEqualTo("https://example.com/doc2");
	}

	@Test // gh-4809
	void annotatedChunkFollowedByNonAnnotatedChunkPreservesAnnotations() {
		ChatCompletionChunk annotated = chunkFromJson("""
				{
					"id": "chatcmpl-test",
					"created": 1777799928,
					"model": "gpt-4o-search-preview",
					"choices": [
						{
							"index": 0,
							"delta": {
								"content": "Cited content: ",
								"annotations": [
									{
										"type": "url_citation",
										"url_citation": {
											"url": "https://example.com/source",
											"title": "Source",
											"start_index": 0,
											"end_index": 13
										}
									}
								]
							},
							"finish_reason": null
						}
					]
				}
				""");
		ChatCompletionChunk nonAnnotated = chunkFromJson("""
				{
					"id": "chatcmpl-test",
					"created": 1777799928,
					"model": "gpt-4o-search-preview",
					"choices": [
						{
							"index": 0,
							"delta": {
								"content": "More content without citations."
							},
							"finish_reason": null
						}
					]
				}
				""");
		ChatCompletionChunk finishChunk = chunkFromJson("""
				{
					"id": "chatcmpl-test",
					"created": 1777799928,
					"model": "gpt-4o-search-preview",
					"choices": [
						{
							"index": 0,
							"delta": {},
							"finish_reason": "stop"
						}
					]
				}
				""");

		ChatCompletionChunk merged = OpenAiChatModel.ChunkMerger
			.mergeChunks(List.of(annotated, nonAnnotated, finishChunk));

		List<ChatCompletionMessage.Annotation> annotations = merged.choices()
			.get(0)
			.delta()
			._additionalProperties()
			.get("annotations")
			.convert(new TypeReference<List<ChatCompletionMessage.Annotation>>() {
			});

		// Original annotation should survive the non-annotated chunk
		assertThat(annotations).hasSize(1);
		assertThat(annotations.get(0).urlCitation().url()).isEqualTo("https://example.com/source");
	}

	@Test // gh-4809
	void emptyAnnotationArrayDoesNotCauseFailure() {
		// Test that an explicit empty annotations array is handled gracefully
		ChatCompletionChunk emptyAnnotations = chunkFromJson("""
				{
					"id": "chatcmpl-test",
					"created": 1777799928,
					"model": "gpt-4o-search-preview",
					"choices": [
						{
							"index": 0,
							"delta": {
								"content": "No citations here: ",
								"annotations": []
							},
							"finish_reason": null
						}
					]
				}
				""");
		ChatCompletionChunk finishChunk = chunkFromJson("""
				{
					"id": "chatcmpl-test",
					"created": 1777799928,
					"model": "gpt-4o-search-preview",
					"choices": [
						{
							"index": 0,
							"delta": {},
							"finish_reason": "stop"
						}
					]
				}
				""");

		ChatCompletionChunk merged = OpenAiChatModel.ChunkMerger.mergeChunks(List.of(emptyAnnotations, finishChunk));

		// An explicit empty array passes through the merge without a stream failure:
		// converting it yields no annotations, and the modeled field stays empty.
		assertThat(merged.choices().get(0).delta()._additionalProperties()).containsKey("annotations");
		assertThat(annotationsOf(merged)).isEmpty();
	}

	@Test // gh-4809
	void explicitNullAnnotationDoesNotCauseFailure() {
		// The OpenAI Java SDK (4.101.0) models annotations only on ChatCompletionMessage,
		// not on the streamed Delta, so an explicit null annotation value arrives as a
		// Delta additional property holding a non-null JsonValue wrapping null.
		ChatCompletionChunk nullAnnotations = chunkFromJson("""
				{
					"id": "chatcmpl-test",
					"created": 1777799928,
					"model": "gpt-4o-search-preview",
					"choices": [
						{
							"index": 0,
							"delta": {
								"content": "No citations here: ",
								"annotations": null
							},
							"finish_reason": null
						}
					]
				}
				""");

		// Must not throw: the modeled field stays empty while the Delta keeps the null
		// as an additional property.
		ChatCompletion merged = OpenAiChatModel.ChunkMerger.chunkToChatCompletion(nullAnnotations);
		assertThat(merged.choices().get(0).message().annotations()).isEmpty();
	}

	@Test // gh-4809
	void annotationsAreNotDuplicatedAcrossBothMessageRepresentations() throws JsonProcessingException {
		ChatCompletionMessage message = OpenAiChatModel.ChunkMerger.chunkToChatCompletion(chunkWithAnnotations())
			.choices()
			.get(0)
			.message();

		// The modeled field and the additional property are two views of the same
		// payload: serializing the message must emit the annotation exactly once.
		String json = ObjectMappers.jsonMapper().writeValueAsString(message);
		assertThat(ObjectMappers.jsonMapper().readTree(json).path("annotations").toString())
			.contains("openai.com/index/chatgpt/");

		// And the additional property must not re-serialize the payload under a second
		// key, which would double every citation.
		int occurrences = StringUtils.countOccurrencesOf(ObjectMappers.jsonMapper().readTree(json).toString(),
				"openai.com/index/chatgpt/");
		assertThat(occurrences).isEqualTo(1);
	}

	@Test // gh-4809
	void multipleDistinctCitationsInSingleChunkArePreserved() {
		ChatCompletionChunk multiCitation = chunkFromJson("""
				{
					"id": "chatcmpl-test",
					"created": 1777799928,
					"model": "gpt-4o-search-preview",
					"choices": [
						{
							"index": 0,
							"delta": {
								"content": "Multiple sources: ",
								"annotations": [
									{
										"type": "url_citation",
										"url_citation": {
											"url": "https://example.com/first",
											"title": "First",
											"start_index": 0,
											"end_index": 14
										}
									},
									{
										"type": "url_citation",
										"url_citation": {
											"url": "https://example.com/second",
											"title": "Second",
											"start_index": 15,
											"end_index": 29
										}
									}
								]
							},
							"finish_reason": null
						}
					]
				}
				""");
		ChatCompletionChunk finishChunk = chunkFromJson("""
				{
					"id": "chatcmpl-test",
					"created": 1777799928,
					"model": "gpt-4o-search-preview",
					"choices": [
						{
							"index": 0,
							"delta": {},
							"finish_reason": "stop"
						}
					]
				}
				""");

		ChatCompletionChunk merged = OpenAiChatModel.ChunkMerger.mergeChunks(List.of(multiCitation, finishChunk));

		List<ChatCompletionMessage.Annotation> annotations = merged.choices()
			.get(0)
			.delta()
			._additionalProperties()
			.get("annotations")
			.convert(new TypeReference<List<ChatCompletionMessage.Annotation>>() {
			});

		assertThat(annotations).hasSize(2);
		assertThat(annotations.get(0).urlCitation().url()).isEqualTo("https://example.com/first");
		assertThat(annotations.get(1).urlCitation().url()).isEqualTo("https://example.com/second");
	}

	/**
	 * A streamed chunk as the OpenAI API sends it for a web search model: a delta
	 * carrying a single url_citation annotation.
	 */
	private static ChatCompletionChunk chunkWithAnnotations() {
		return chunkFromJson("""
				{
					"id": "chatcmpl-test",
					"object": "chat.completion.chunk",
					"created": 1777799928,
					"model": "gpt-4o-search-preview",
					"choices": [
						{
							"index": 0,
							"delta": {
								"role": "assistant",
								"content": "According to OpenAI",
								"annotations": [
									{
										"type": "url_citation",
										"url_citation": {
											"url": "https://openai.com/index/chatgpt/",
											"title": "Introducing ChatGPT",
											"start_index": 0,
											"end_index": 18
										}
									}
								]
							},
							"finish_reason": null
						}
					]
				}
				""");
	}

	private static ChatCompletionChunk chunkFromJson(String json) {
		try {
			return ObjectMappers.jsonMapper().readValue(json, ChatCompletionChunk.class);
		}
		catch (JsonProcessingException ex) {
			throw new IllegalStateException(ex);
		}
	}

	/**
	 * The web search annotations carried by the delta of a chunk as an additional
	 * property, where the streamed Delta keeps them.
	 */
	private static List<ChatCompletionMessage.Annotation> annotationsOf(ChatCompletionChunk chunk) {
		return chunk.choices()
			.get(0)
			.delta()
			._additionalProperties()
			.get("annotations")
			.convert(new TypeReference<List<ChatCompletionMessage.Annotation>>() {
			});
	}

}
