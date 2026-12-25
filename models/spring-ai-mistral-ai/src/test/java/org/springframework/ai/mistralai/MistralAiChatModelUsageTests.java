/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mistralai;

import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.mistralai.api.MistralAiApi;
import org.springframework.ai.mistralai.api.MistralAiApi.ChatCompletion;
import org.springframework.ai.mistralai.api.MistralAiApi.ChatCompletionChunk;
import org.springframework.ai.mistralai.api.MistralAiApi.ChatCompletionRequest;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.mock;

class MistralAiChatModelUsageTests {

	private final MistralAiApi api = mock();

	private final MistralAiChatModel model = MistralAiChatModel.builder().mistralAiApi(this.api).build();

	@Test
	void cachedTokensAreReportedWithoutChangingTotals() {
		Usage usage = callWithUsage("""
				{
					"prompt_tokens": 1029, "completion_tokens": 30, "total_tokens": 1059,
					"prompt_tokens_details": {"cached_tokens": 1024}
				}
				""");

		assertThat(usage.getPromptTokens()).isEqualTo(1029);
		assertThat(usage.getCompletionTokens()).isEqualTo(30);
		assertThat(usage.getTotalTokens()).isEqualTo(1059);
		assertThat(usage.getCacheReadInputTokens()).isEqualTo(1024L);
		assertThat(usage.getCacheWriteInputTokens()).isNull();
	}

	@Test
	void missingPromptDetailsLeaveCacheReadsUnknown() {
		Usage usage = callWithUsage("""
				{"prompt_tokens": 10, "completion_tokens": 1, "total_tokens": 11}
				""");

		assertThat(usage.getCacheReadInputTokens()).isNull();
	}

	@Test
	void audioTokensAreAvailableInNativeUsageWithoutImplyingCacheReads() {
		Usage usage = callWithUsage("""
				{
					"prompt_tokens": 10, "completion_tokens": 1, "total_tokens": 11,
					"prompt_tokens_details": {"audio_tokens": 8}
				}
				""");

		var nativeUsage = (MistralAiApi.Usage) usage.getNativeUsage();
		assertThat(nativeUsage.promptTokensDetails().audioTokens()).isEqualTo(8L);
		assertThat(usage.getCacheReadInputTokens()).isNull();
	}

	@Test
	void streamedUsagePreservesExplicitZeroCacheReads() {
		var chunk = JsonMapper.shared().readValue("""
				{
					"id": "id", "object": "chat.completion.chunk", "created": 1, "model": "mistral-small",
					"choices": [
						{"index": 0, "delta": {"role": "assistant", "content": "Hi"}, "finish_reason": "stop"}
					],
					"usage": {
						"prompt_tokens": 10, "completion_tokens": 1, "total_tokens": 11,
						"prompt_tokens_details": {"cached_tokens": 0}
					}
				}
				""", ChatCompletionChunk.class);
		given(this.api.chatCompletionStream(any(ChatCompletionRequest.class))).willReturn(Flux.just(chunk));

		var response = this.model.stream(new Prompt("Hi")).blockLast();

		assertThat(response.getMetadata().getUsage().getCacheReadInputTokens()).isEqualTo(0L);
	}

	private Usage callWithUsage(String usage) {
		var completion = JsonMapper.shared().readValue("""
				{
					"id": "id", "object": "chat.completion", "created": 1, "model": "mistral-small",
					"choices": [
						{"index": 0, "message": {"role": "assistant", "content": "Hi"}, "finish_reason": "stop"}
					],
					"usage": %s
				}
				""".formatted(usage), ChatCompletion.class);
		given(this.api.chatCompletionEntity(any(ChatCompletionRequest.class)))
			.willReturn(ResponseEntity.ok(completion));

		return this.model.call(new Prompt("Hi")).getMetadata().getUsage();
	}

}
