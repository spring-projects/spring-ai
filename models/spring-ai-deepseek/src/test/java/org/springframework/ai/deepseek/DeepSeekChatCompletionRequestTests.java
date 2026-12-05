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

package org.springframework.ai.deepseek;

import java.net.URI;
import java.util.List;

import org.junit.jupiter.api.Test;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.content.Media;
import org.springframework.ai.deepseek.api.DeepSeekApi;
import org.springframework.ai.deepseek.api.DeepSeekApi.ChatCompletionMessage;
import org.springframework.ai.deepseek.api.DeepSeekApi.ChatCompletionRequest.ReasoningEffort;
import org.springframework.ai.deepseek.api.DeepSeekApi.ChatCompletionRequest.Thinking;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link DeepSeekApi.ChatCompletionRequest}.
 *
 * @author Geng Rong
 * @author guan xu
 */
@SuppressWarnings("removal")
public class DeepSeekChatCompletionRequestTests {

	@Test
	public void createRequestWithChatOptions() {

		var client = DeepSeekChatModel.builder().deepSeekApi(DeepSeekApi.builder().apiKey("TEST").build()).build();

		var prompt = new Prompt("Test message content",
				DeepSeekChatOptions.builder().model("DEFAULT_MODEL").temperature(66.6).build());

		var request = client.createRequest(prompt, false);

		assertThat(request.messages()).hasSize(1);
		assertThat(request.stream()).isFalse();

		assertThat(request.model()).isEqualTo("DEFAULT_MODEL");
		assertThat(request.temperature()).isEqualTo(66.6D);

		request = client.createRequest(new Prompt("Test message content",
				DeepSeekChatOptions.builder().model("PROMPT_MODEL").temperature(99.9D).build()), true);

		assertThat(request.messages()).hasSize(1);
		assertThat(request.stream()).isTrue();

		assertThat(request.model()).isEqualTo("PROMPT_MODEL");
		assertThat(request.temperature()).isEqualTo(99.9D);
	}

	@Test
	public void createRequestWithReasoningContent() {
		var client = DeepSeekChatModel.builder().deepSeekApi(DeepSeekApi.builder().apiKey("TEST").build()).build();

		DeepSeekAssistantMessage assistantMessage = DeepSeekAssistantMessage.builder()
			.content("The answer is 42")
			.reasoningContent("Let me think about this step by step...")
			.build();

		var prompt = new Prompt(List.of(assistantMessage),
				DeepSeekChatOptions.builder().model("deepseek-reasoner").build());

		var request = client.createRequest(prompt, false);

		assertThat(request.messages()).hasSize(1);
		ChatCompletionMessage message = request.messages().get(0);
		assertThat(message.role()).isEqualTo(ChatCompletionMessage.Role.ASSISTANT);
		assertThat(message.content()).isEqualTo("The answer is 42");
		assertThat(message.reasoningContent()).isEqualTo("Let me think about this step by step...");
	}

	@Test
	public void createRequestWithNullReasoningContent() {
		var client = DeepSeekChatModel.builder().deepSeekApi(DeepSeekApi.builder().apiKey("TEST").build()).build();

		DeepSeekAssistantMessage assistantMessage = DeepSeekAssistantMessage.builder()
			.content("The answer is 42")
			.build();

		var prompt = new Prompt(List.of(assistantMessage),
				DeepSeekChatOptions.builder().model("deepseek-reasoner").build());

		var request = client.createRequest(prompt, false);

		assertThat(request.messages()).hasSize(1);
		ChatCompletionMessage message = request.messages().get(0);
		assertThat(message.role()).isEqualTo(ChatCompletionMessage.Role.ASSISTANT);
		assertThat(message.content()).isEqualTo("The answer is 42");
		assertThat(message.reasoningContent()).isNull();
	}

	@Test
	public void createRequestWithRegularAssistantMessage() {
		var client = DeepSeekChatModel.builder().deepSeekApi(DeepSeekApi.builder().apiKey("TEST").build()).build();

		AssistantMessage assistantMessage = new AssistantMessage("The answer is 42");

		var prompt = new Prompt(List.of(assistantMessage),
				DeepSeekChatOptions.builder().model("deepseek-reasoner").build());

		var request = client.createRequest(prompt, false);

		assertThat(request.messages()).hasSize(1);
		ChatCompletionMessage message = request.messages().get(0);
		assertThat(message.role()).isEqualTo(ChatCompletionMessage.Role.ASSISTANT);
		assertThat(message.content()).isEqualTo("The answer is 42");
		assertThat(message.reasoningContent()).isNull();
	}

	@Test
	public void createRequestWithReasoningContentAndPrefix() {
		var client = DeepSeekChatModel.builder().deepSeekApi(DeepSeekApi.builder().apiKey("TEST").build()).build();

		DeepSeekAssistantMessage assistantMessage = DeepSeekAssistantMessage.builder()
			.content("")
			.reasoningContent("Thinking in progress...")
			.prefix(true)
			.build();

		var prompt = new Prompt(List.of(assistantMessage),
				DeepSeekChatOptions.builder().model("deepseek-reasoner").build());

		var request = client.createRequest(prompt, false);

		assertThat(request.messages()).hasSize(1);
		ChatCompletionMessage message = request.messages().get(0);
		assertThat(message.role()).isEqualTo(ChatCompletionMessage.Role.ASSISTANT);
		assertThat(message.prefix()).isTrue();
		assertThat(message.reasoningContent()).isEqualTo("Thinking in progress...");
	}

	@Test
	public void createRequestWithThinking() {
		var client = DeepSeekChatModel.builder().deepSeekApi(DeepSeekApi.builder().apiKey("TEST").build()).build();

		var setThinkingEnabledPrompt = new Prompt("Test message content",
				DeepSeekChatOptions.builder().model("DEFAULT_MODEL").thinking(Thinking.ENABLED).build());
		var setThinkingEnabledRequest = client.createRequest(setThinkingEnabledPrompt, false);

		var setThinkingDisabledPrompt = new Prompt("Test message content",
				DeepSeekChatOptions.builder().model("DEFAULT_MODEL").thinking(Thinking.DISABLED).build());
		var setThinkingDisabledRequest = client.createRequest(setThinkingDisabledPrompt, false);

		var enableThinkingPrompt = new Prompt("Test message content",
				DeepSeekChatOptions.builder().model("DEFAULT_MODEL").enableThinking().build());
		var enableThinkingRequest = client.createRequest(enableThinkingPrompt, false);

		var disableThinkingPrompt = new Prompt("Test message content",
				DeepSeekChatOptions.builder().model("DEFAULT_MODEL").disableThinking().build());
		var disableThinkingRequest = client.createRequest(disableThinkingPrompt, false);

		assertThat(setThinkingEnabledRequest.thinking()).isEqualTo(Thinking.ENABLED);
		assertThat(setThinkingDisabledRequest.thinking()).isEqualTo(Thinking.DISABLED);
		assertThat(enableThinkingRequest.thinking()).isEqualTo(Thinking.ENABLED);
		assertThat(disableThinkingRequest.thinking()).isEqualTo(Thinking.DISABLED);
	}

	@Test
	public void createRequestWithoutThinking() {
		var client = DeepSeekChatModel.builder().deepSeekApi(DeepSeekApi.builder().apiKey("TEST").build()).build();

		var prompt = new Prompt("Test message content", DeepSeekChatOptions.builder().model("DEFAULT_MODEL").build());

		var request = client.createRequest(prompt, false);

		assertThat(request.thinking()).isNull();
	}

	@Test
	public void createRequestWithReasoningEffort() {
		var client = DeepSeekChatModel.builder().deepSeekApi(DeepSeekApi.builder().apiKey("TEST").build()).build();

		var setReasoningEffortMaxPrompt = new Prompt("Test message content",
				DeepSeekChatOptions.builder().model("DEFAULT_MODEL").reasoningEffort(ReasoningEffort.MAX).build());
		var setReasoningEffortMaxRequest = client.createRequest(setReasoningEffortMaxPrompt, false);

		var setReasoningEffortHighPrompt = new Prompt("Test message content",
				DeepSeekChatOptions.builder().model("DEFAULT_MODEL").reasoningEffort(ReasoningEffort.HIGH).build());
		var setReasoningEffortHighRequest = client.createRequest(setReasoningEffortHighPrompt, false);

		var reasoningEffortMaxPrompt = new Prompt("Test message content",
				DeepSeekChatOptions.builder().model("DEFAULT_MODEL").reasoningEffortMax().build());
		var reasoningEffortMaxRequest = client.createRequest(reasoningEffortMaxPrompt, false);

		var reasoningEffortHighPrompt = new Prompt("Test message content",
				DeepSeekChatOptions.builder().model("DEFAULT_MODEL").reasoningEffortHigh().build());
		var reasoningEffortHighRequest = client.createRequest(reasoningEffortHighPrompt, false);

		assertThat(setReasoningEffortMaxRequest.reasoningEffort()).isEqualTo(ReasoningEffort.MAX);
		assertThat(setReasoningEffortHighRequest.reasoningEffort()).isEqualTo(ReasoningEffort.HIGH);
		assertThat(reasoningEffortMaxRequest.reasoningEffort()).isEqualTo(ReasoningEffort.MAX);
		assertThat(reasoningEffortHighRequest.reasoningEffort()).isEqualTo(ReasoningEffort.HIGH);
	}

	@Test
	public void createRequestWithoutReasoningEffort() {
		var client = DeepSeekChatModel.builder().deepSeekApi(DeepSeekApi.builder().apiKey("TEST").build()).build();

		var prompt = new Prompt("Test message content", DeepSeekChatOptions.builder().model("DEFAULT_MODEL").build());

		var request = client.createRequest(prompt, false);

		assertThat(request.reasoningEffort()).isNull();
	}

	@Test
	public void createRequestWithImageMediaUrl() {
		var client = DeepSeekChatModel.builder().deepSeekApi(DeepSeekApi.builder().apiKey("TEST").build()).build();

		var userMessage = UserMessage.builder()
			.text("What's in this image?")
			.media(new Media(Media.Format.IMAGE_PNG, URI.create("https://example.com/test.png")))
			.build();
		var prompt = new Prompt(userMessage, DeepSeekChatOptions.builder().model("deepseek-flash").build());

		var request = client.createRequest(prompt, false);

		assertThat(request.messages()).hasSize(1);
		ChatCompletionMessage message = request.messages().get(0);
		assertThat(message.role()).isEqualTo(ChatCompletionMessage.Role.USER);
		assertThat(message.content()).isInstanceOf(List.class);
		@SuppressWarnings("unchecked")
		var contentChunks = (List<ChatCompletionMessage.ContentChunk>) message.content();
		assertThat(contentChunks).hasSize(2);
		var textChunk = (ChatCompletionMessage.TextChunk) contentChunks.get(0);
		assertThat(textChunk.text()).isEqualTo("What's in this image?");
		var imageUrlChunk = (ChatCompletionMessage.ImageUrlChunk) contentChunks.get(1);
		assertThat(imageUrlChunk.imageUrl().url()).isEqualTo("https://example.com/test.png");
	}

	@Test
	public void createRequestWithImageMediaBytes() {
		var client = DeepSeekChatModel.builder().deepSeekApi(DeepSeekApi.builder().apiKey("TEST").build()).build();

		var userMessage = UserMessage.builder()
			.text("Describe this image.")
			.media(new Media(Media.Format.IMAGE_PNG,
					new org.springframework.core.io.ByteArrayResource(new byte[] { 1, 2, 3 })))
			.build();
		var prompt = new Prompt(userMessage, DeepSeekChatOptions.builder().model("deepseek-flash").build());

		var request = client.createRequest(prompt, false);

		ChatCompletionMessage message = request.messages().get(0);
		@SuppressWarnings("unchecked")
		var contentChunks = (List<ChatCompletionMessage.ContentChunk>) message.content();
		assertThat(contentChunks).hasSize(2);
		var imageUrlChunk = (ChatCompletionMessage.ImageUrlChunk) contentChunks.get(1);
		assertThat(imageUrlChunk.imageUrl().url())
			.isEqualTo("data:image/png;base64," + java.util.Base64.getEncoder().encodeToString(new byte[] { 1, 2, 3 }));
	}

	@Test
	public void createRequestWithoutMediaKeepsStringContent() {
		var client = DeepSeekChatModel.builder().deepSeekApi(DeepSeekApi.builder().apiKey("TEST").build()).build();

		var prompt = new Prompt("Test message content", DeepSeekChatOptions.builder().model("DEFAULT_MODEL").build());

		var request = client.createRequest(prompt, false);

		assertThat(request.messages().get(0).content()).isEqualTo("Test message content");
	}

	@Test
	public void multimodalContentSerializesToJsonArray() throws Exception {
		var client = DeepSeekChatModel.builder().deepSeekApi(DeepSeekApi.builder().apiKey("TEST").build()).build();

		var userMessage = UserMessage.builder()
			.text("What's in this image?")
			.media(new Media(Media.Format.IMAGE_PNG, URI.create("https://example.com/test.png")))
			.build();
		var prompt = new Prompt(userMessage, DeepSeekChatOptions.builder().model("deepseek-flash").build());

		var request = client.createRequest(prompt, false);

		var json = new org.springframework.ai.util.JsonHelper().toJson(request.messages().get(0));
		assertThat(json).isEqualTo("{\"content\":[{\"type\":\"text\",\"text\":\"What's in this image?\"},"
				+ "{\"type\":\"image_url\",\"image_url\":{\"url\":\"https://example.com/test.png\"}}],"
				+ "\"role\":\"user\"}");
	}

}
