/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.deepseek;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

import org.junit.jupiter.api.Test;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.messages.part.MediaPart;
import org.springframework.ai.chat.messages.part.TextPart;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.content.Media;
import org.springframework.ai.deepseek.api.DeepSeekApi;
import org.springframework.ai.deepseek.api.DeepSeekApi.ChatCompletionMessage;
import org.springframework.ai.deepseek.api.DeepSeekApi.ChatCompletionMessage.MediaContent;
import org.springframework.ai.deepseek.api.DeepSeekApi.ChatCompletionMessage.MediaContent.ImageUrl;
import org.springframework.ai.deepseek.api.DeepSeekApi.ChatCompletionRequest.ReasoningEffort;
import org.springframework.ai.deepseek.api.DeepSeekApi.ChatCompletionRequest.Thinking;
import org.springframework.ai.util.JsonHelper;
import org.springframework.util.MimeTypeUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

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
	@SuppressWarnings("unchecked")
	public void createRequestWithUserImageUrl() {
		var client = DeepSeekChatModel.builder().deepSeekApi(DeepSeekApi.builder().apiKey("TEST").build()).build();

		var imageUri = URI.create("https://example.com/diagnostic.png");
		var userMessage = UserMessage.builder()
			.text("Describe this image")
			.media(new Media(MimeTypeUtils.IMAGE_PNG, imageUri))
			.build();
		var prompt = new Prompt(userMessage, DeepSeekChatOptions.builder().model("deepseek-v4-flash").build());

		var request = client.createRequest(prompt, false);

		assertThat(request.messages()).hasSize(1);
		ChatCompletionMessage message = request.messages().get(0);
		assertThat(message.role()).isEqualTo(ChatCompletionMessage.Role.USER);
		assertThat(message.content()).isNull();
		assertThat(message.rawContent()).isInstanceOf(List.class);
		List<MediaContent> blocks = (List<MediaContent>) message.rawContent();
		assertThat(blocks).containsExactly(new MediaContent("Describe this image"),
				new MediaContent(new ImageUrl("https://example.com/diagnostic.png")));

		String json = new JsonHelper().toJson(message);
		assertThat(json).contains("\"type\":\"text\"", "\"text\":\"Describe this image\"", "\"type\":\"image_url\"",
				"\"url\":\"https://example.com/diagnostic.png\"");
	}

	@Test
	@SuppressWarnings("unchecked")
	public void createRequestWithUserImageBytesAndInterleavedParts() {
		var client = DeepSeekChatModel.builder().deepSeekApi(DeepSeekApi.builder().apiKey("TEST").build()).build();

		byte[] bytes = "png-bytes".getBytes(StandardCharsets.UTF_8);
		String expectedDataUri = "data:image/png;base64," + Base64.getEncoder().encodeToString(bytes);
		var userMessage = UserMessage.builder()
			.part(TextPart.of("Before"))
			.part(MediaPart.of(Media.builder().mimeType(MimeTypeUtils.IMAGE_PNG).data(bytes).build()))
			.part(TextPart.of("After"))
			.build();

		var request = client.createRequest(
				new Prompt(userMessage, DeepSeekChatOptions.builder().model("deepseek-v4-flash").build()), true);

		assertThat(request.stream()).isTrue();
		ChatCompletionMessage message = request.messages().get(0);
		List<MediaContent> blocks = (List<MediaContent>) message.rawContent();
		assertThat(blocks).containsExactly(new MediaContent("Before"), new MediaContent(new ImageUrl(expectedDataUri)),
				new MediaContent("After"));
	}

	@Test
	@SuppressWarnings("unchecked")
	public void createRequestWithImageOnlyUserMessage() {
		var client = DeepSeekChatModel.builder().deepSeekApi(DeepSeekApi.builder().apiKey("TEST").build()).build();

		var userMessage = UserMessage.builder()
			.media(new Media(MimeTypeUtils.IMAGE_JPEG, URI.create("https://example.com/photo.jpg")))
			.build();

		var request = client.createRequest(
				new Prompt(userMessage, DeepSeekChatOptions.builder().model("deepseek-v4-flash").build()), false);

		ChatCompletionMessage message = request.messages().get(0);
		List<MediaContent> blocks = (List<MediaContent>) message.rawContent();
		assertThat(blocks).containsExactly(new MediaContent(new ImageUrl("https://example.com/photo.jpg")));
	}

	@Test
	public void createRequestRejectsUnsupportedUserMediaMimeType() {
		var client = DeepSeekChatModel.builder().deepSeekApi(DeepSeekApi.builder().apiKey("TEST").build()).build();

		var userMessage = UserMessage.builder()
			.text("Listen")
			.media(new Media(MimeTypeUtils.parseMimeType("audio/mpeg"), URI.create("https://example.com/audio.mp3")))
			.build();
		var prompt = new Prompt(userMessage, DeepSeekChatOptions.builder().model("deepseek-v4-flash").build());

		assertThatIllegalArgumentException().isThrownBy(() -> client.createRequest(prompt, false))
			.withMessageContaining("Unsupported media mime type");
	}

	@Test
	public void chatCompletionMessageStringContentDeserializesToContent() {
		ChatCompletionMessage message = new JsonHelper().fromJson("{\"role\":\"assistant\",\"content\":\"hello\"}",
				ChatCompletionMessage.class);

		assertThat(message).isNotNull();
		assertThat(message.content()).isEqualTo("hello");
		assertThat(message.rawContent()).isEqualTo("hello");
	}

}
