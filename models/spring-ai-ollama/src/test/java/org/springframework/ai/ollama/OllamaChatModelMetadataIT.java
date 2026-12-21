/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.ollama;

import io.micrometer.observation.tck.TestObservationRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.ai.chat.metadata.ChatGenerationMetadata;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.ai.ollama.api.OllamaChatOptions;
import org.springframework.ai.ollama.api.OllamaModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * ITs for {@link OllamaChatModel} asserting AI metadata.
 *
 * @author Sun Yuhan
 * @author Ilayaperumal Gopinathan
 */
@SpringBootTest(classes = OllamaChatModelMetadataIT.Config.class)
class OllamaChatModelMetadataIT extends BaseOllamaIT {

	private static final String MODEL = OllamaModel.QWEN_3_06B.getName();

	@Autowired
	TestObservationRegistry observationRegistry;

	@Autowired
	OllamaChatModel chatModel;

	@BeforeEach
	void beforeEach() {
		this.observationRegistry.clear();
	}

	@Test
	void ollamaThinkingMetadataCaptured() {
		var options = OllamaChatOptions.builder().model(MODEL).enableThinking().build();

		Prompt prompt = new Prompt("Why is the sky blue?", options);

		ChatResponse chatResponse = this.chatModel.call(prompt);
		assertThat(chatResponse.getResult().getOutput().getText()).isNotEmpty();

		chatResponse.getResults().forEach(generation -> {
			ChatGenerationMetadata chatGenerationMetadata = generation.getMetadata();
			assertThat(chatGenerationMetadata).isNotNull();
			assertThat(chatGenerationMetadata.containsKey("thinking")).isTrue();
		});
	}

	@Test
	void ollamaThinkingMetadataNotCapturedWhenSetThinkFlagToFalse() {
		// Note: Thinking-capable models (e.g., qwen3:*) auto-enable thinking by default
		// in Ollama 0.12+.
		// This test explicitly disables thinking to verify null metadata is returned.
		var options = OllamaChatOptions.builder().model(MODEL).disableThinking().build();

		Prompt prompt = new Prompt("Why is the sky blue?", options);

		ChatResponse chatResponse = this.chatModel.call(prompt);
		assertThat(chatResponse.getResult().getOutput().getText()).isNotEmpty();

		chatResponse.getResults().forEach(generation -> {
			ChatGenerationMetadata chatGenerationMetadata = generation.getMetadata();
			assertThat(chatGenerationMetadata).isNotNull();
			var thinking = chatGenerationMetadata.get("thinking");
			assertThat(thinking).isNull();
		});
	}

	@Test
	void ollamaThinkingMetadataCapturedInStreaming() {
		var options = OllamaChatOptions.builder().model(MODEL).enableThinking().build();
		Prompt prompt = new Prompt("Why is the sky blue?", options);
		var responses = this.chatModel.stream(prompt).collectList().block();
		assertThat(responses).isNotNull().isNotEmpty();

		// At least one response should contain thinking metadata
		boolean hasThinkingMetadata = responses.stream()
			.flatMap(response -> response.getResults().stream())
			.map(generation -> generation.getMetadata())
			.anyMatch(metadata -> metadata != null && metadata.containsKey("thinking"));

		assertThat(hasThinkingMetadata).isTrue();
	}

	@Test
	void ollamaThinkingMetadataNotCapturedInStreamingWhenSetThinkFlagToFalse() {
		// Note: Thinking-capable models (e.g., qwen3:*) auto-enable thinking by default
		// in Ollama 0.12+.
		// This test explicitly disables thinking to verify null metadata is returned.
		var options = OllamaChatOptions.builder().model(MODEL).disableThinking().build();

		Prompt prompt = new Prompt("Why is the sky blue?", options);
		var responses = this.chatModel.stream(prompt).collectList().block();
		assertThat(responses).isNotNull().isNotEmpty();

		// No response should contain thinking metadata
		boolean hasThinkingMetadata = responses.stream()
			.flatMap(response -> response.getResults().stream())
			.map(generation -> generation.getMetadata())
			.anyMatch(metadata -> metadata != null && metadata.containsKey("thinking"));

		assertThat(hasThinkingMetadata).isFalse();
	}

	@SpringBootConfiguration
	static class Config {

		@Bean
		public TestObservationRegistry observationRegistry() {
			return TestObservationRegistry.create();
		}

		@Bean
		public OllamaApi ollamaApi() {
			return initializeOllama(MODEL);
		}

		@Bean
		public OllamaChatModel openAiChatModel(OllamaApi ollamaApi, TestObservationRegistry observationRegistry) {
			return OllamaChatModel.builder().ollamaApi(ollamaApi).observationRegistry(observationRegistry).build();
		}

	}

}
