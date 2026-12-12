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

package org.springframework.ai.mistralai.api;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import reactor.core.publisher.Flux;

import org.springframework.ai.mistralai.ThinkingModelSource;
import org.springframework.ai.mistralai.ThinkingModelUtils;
import org.springframework.ai.mistralai.api.MistralAiApi.ChatCompletion;
import org.springframework.ai.mistralai.api.MistralAiApi.ChatCompletionChunk;
import org.springframework.ai.mistralai.api.MistralAiApi.ChatCompletionMessage;
import org.springframework.ai.mistralai.api.MistralAiApi.ChatCompletionMessage.ChatCompletionFunction;
import org.springframework.ai.mistralai.api.MistralAiApi.ChatCompletionMessage.ContentChunk;
import org.springframework.ai.mistralai.api.MistralAiApi.ChatCompletionMessage.ImageUrlChunk;
import org.springframework.ai.mistralai.api.MistralAiApi.ChatCompletionMessage.ImageUrlChunk.ImageUrl;
import org.springframework.ai.mistralai.api.MistralAiApi.ChatCompletionMessage.ReferenceChunk;
import org.springframework.ai.mistralai.api.MistralAiApi.ChatCompletionMessage.Role;
import org.springframework.ai.mistralai.api.MistralAiApi.ChatCompletionMessage.TextChunk;
import org.springframework.ai.mistralai.api.MistralAiApi.ChatCompletionMessage.ThinkChunk;
import org.springframework.ai.mistralai.api.MistralAiApi.ChatCompletionMessage.ToolCall;
import org.springframework.ai.mistralai.api.MistralAiApi.ChatCompletionRequest;
import org.springframework.ai.mistralai.api.MistralAiApi.ChatCompletionRequest.ToolChoice;
import org.springframework.ai.mistralai.api.MistralAiApi.Embedding;
import org.springframework.ai.mistralai.api.MistralAiApi.EmbeddingList;
import org.springframework.ai.mistralai.api.MistralAiApi.FunctionTool;
import org.springframework.boot.test.json.BasicJsonTester;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MimeTypeUtils;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author Christian Tzolov
 * @author Thomas Vitale
 * @author Jason Smith
 * @author Nicolas Krier
 * @since 0.8.1
 */
@EnabledIfEnvironmentVariable(named = "MISTRAL_AI_API_KEY", matches = ".+")
class MistralAiApiIT {

	/**
	 * Model for the citation test. {@code mistral-large-latest} points to Mistral Large
	 * 4, a reasoning model that answers from its own knowledge without reference chunks.
	 */
	private static final String CITATION_MODEL = "mistral-large-2512";

	private static final int MAX_EXTRA_TOOL_ROUNDS = 3;

	private final MistralAiApi mistralAiApi = MistralAiApi.builder()
		.apiKey(System.getenv("MISTRAL_AI_API_KEY"))
		.build();

	@Test
	void chatCompletionEntityWithStringContent() {
		ChatCompletionMessage chatCompletionMessage = new ChatCompletionMessage("Hello world", Role.USER);
		ResponseEntity<ChatCompletion> response = this.mistralAiApi.chatCompletionEntity(new ChatCompletionRequest(
				List.of(chatCompletionMessage), MistralAiApi.ChatModel.MISTRAL_SMALL.getValue(), 0.8, false));

		assertThat(response).isNotNull();
		assertThat(response.getBody()).isNotNull();
	}

	@Test
	void chatCompletionEntityWithTextChunkAndImageUrlChunkContent() throws IOException {
		var imageData = new ClassPathResource("test.png").getContentAsByteArray();
		List<ContentChunk> contentChunks = List.of(new TextChunk("Can you describe the content of this picture?"),
				new ImageUrlChunk(ImageUrl.fromImageData(MimeTypeUtils.IMAGE_PNG, imageData)));
		var chatCompletionRequest = new ChatCompletionRequest(
				List.of(new ChatCompletionMessage(contentChunks, Role.USER)),
				MistralAiApi.ChatModel.MISTRAL_MEDIUM.getValue());
		var responseEntity = this.mistralAiApi.chatCompletionEntity(chatCompletionRequest);

		assertThat(responseEntity).isNotNull();
		assertThat(responseEntity.getStatusCode().is2xxSuccessful()).isTrue();
		var chatCompletion = responseEntity.getBody();
		assertThat(chatCompletion).isNotNull();
		var choices = chatCompletion.choices();
		assertThat(choices).hasSize(1);
		var chatCompletionMessage = choices.get(0).message();
		var content = extractTextContent(chatCompletionMessage);
		assertThat(content).contains("bananas").contains("apples");
	}

	@ThinkingModelSource
	@ParameterizedTest
	void chatCompletionEntityWithThinkingModel(MistralAiApi.ChatModel chatModel) {
		var chatCompletionRequest = createChatCompletionRequest(chatModel, false);
		var responseEntity = this.mistralAiApi.chatCompletionEntity(chatCompletionRequest);

		assertThat(responseEntity).isNotNull();
		assertThat(responseEntity.getStatusCode().is2xxSuccessful()).isTrue();
		var chatCompletion = responseEntity.getBody();
		assertThat(chatCompletion).isNotNull();
		var choices = chatCompletion.choices();
		assertThat(choices).hasSize(1);
		var chatCompletionMessage = choices.get(0).message();
		var content = extractTextContent(chatCompletionMessage);
		assertThat(content).contains("Jupiter");
		var thinkingContent = extractThinkingTextContent(chatCompletionMessage);
		assertThat(thinkingContent).isNotEmpty();
	}

	@Test
	void chatCompletionEntityWithSystemMessage() {
		ChatCompletionMessage userMessage = new ChatCompletionMessage(
				"Tell me about 3 famous pirates from the Golden Age of Piracy and why they did?", Role.USER);
		ChatCompletionMessage systemMessage = new ChatCompletionMessage("""
				You are an AI assistant that helps people find information.
				Your name is Bob.
				You should reply to the user's request with your name and also in the style of a pirate.
				""", Role.SYSTEM);

		ResponseEntity<ChatCompletion> response = this.mistralAiApi.chatCompletionEntity(new ChatCompletionRequest(
				List.of(systemMessage, userMessage), MistralAiApi.ChatModel.MISTRAL_SMALL.getValue(), 0.8, false));

		assertThat(response).isNotNull();
		assertThat(response.getBody()).isNotNull();
	}

	@Test
	void chatCompletionStream() {
		ChatCompletionMessage chatCompletionMessage = new ChatCompletionMessage("Hello world", Role.USER);
		Flux<ChatCompletionChunk> response = this.mistralAiApi.chatCompletionStream(new ChatCompletionRequest(
				List.of(chatCompletionMessage), MistralAiApi.ChatModel.MISTRAL_SMALL.getValue(), 0.8, true));

		assertThat(response).isNotNull();
		assertThat(response.collectList().block()).isNotNull();
	}

	@ThinkingModelSource
	@ParameterizedTest
	void chatCompletionStreamWithThinkingModel(MistralAiApi.ChatModel chatModel) {
		var chatCompletionRequest = createChatCompletionRequest(chatModel, true);
		var chatCompletionChunkFlux = this.mistralAiApi.chatCompletionStream(chatCompletionRequest);

		assertThat(chatCompletionChunkFlux).isNotNull();
		var chatCompletionChunks = chatCompletionChunkFlux.collectList().block();
		assertThat(chatCompletionChunks).isNotNull();
		var hasContent = hasContent(chatCompletionChunks, ChatCompletionMessage::extractTextContent);
		assertThat(hasContent).isTrue();
		var hasThinkingContent = hasContent(chatCompletionChunks, ChatCompletionMessage::extractThinkingTextContent);
		assertThat(hasThinkingContent).isTrue();
	}

	@Test
	void embeddings() {
		ResponseEntity<EmbeddingList<Embedding>> response = this.mistralAiApi
			.embeddings(new MistralAiApi.EmbeddingRequest<>("Hello world"));

		assertThat(response).isNotNull();
		assertThat(response.getBody()).isNotNull();
		assertThat(response.getBody().data()).hasSize(1);
		assertThat(response.getBody().data().get(0).embedding()).hasSize(1024);
	}

	/**
	 * This integration test verifies the correct handling of citations and references in
	 * responses generated by Mistral Large model, as described in the
	 * <a href="https://docs.mistral.ai/capabilities/citations">Mistral AI Citations &
	 * References Documentation</a>.
	 */
	@Test
	void chatCompletionEntityWithTextChunkAndReferenceChunkContent() {
		var functionName = "get_information";
		var messages = new ArrayList<>(createChatCompletionMessages(functionName));
		var chatCompletionMessage = callChatCompletion(messages, functionName);

		// A model may think first and call the tool again before answering: answer
		// every further call with the same references
		for (int round = 0; round < MAX_EXTRA_TOOL_ROUNDS && hasToolCalls(chatCompletionMessage); round++) {
			messages.add(chatCompletionMessage);
			for (var toolCall : chatCompletionMessage.toolCalls()) {
				messages.add(new ChatCompletionMessage(extractReferencesAsJsonString(), Role.TOOL,
						toolCall.function().name(), null, toolCall.id()));
			}
			chatCompletionMessage = callChatCompletion(messages, functionName);
		}
		assertThat(hasToolCalls(chatCompletionMessage))
			.as("the model still calls the tool after %d extra rounds", MAX_EXTRA_TOOL_ROUNDS)
			.isFalse();

		var content = chatCompletionMessage.content();
		assertThat(content).isInstanceOf(List.class);
		// Thinking, if any, comes before the answer
		var answerChunks = ((List<ContentChunk>) content).stream()
			.filter(chunk -> !(chunk instanceof ThinkChunk))
			.toList();
		assertThat(answerChunks).first()
			.isInstanceOfSatisfying(TextChunk.class, text -> assertThat(text.text()).contains("Nihon Hidankyo"));
		assertThat(answerChunks).anySatisfy(chunk -> assertThat(chunk).isInstanceOfSatisfying(ReferenceChunk.class,
				reference -> assertThat(reference.referenceIds()).contains(0)));
		assertThat(answerChunks).last()
			.isInstanceOfSatisfying(TextChunk.class, text -> assertThat(text.text()).isNotEmpty());
	}

	private ChatCompletionMessage callChatCompletion(List<ChatCompletionMessage> messages, String functionName) {
		var responseEntity = this.mistralAiApi
			.chatCompletionEntity(createChatCompletionRequest(messages, functionName));
		assertThat(responseEntity).isNotNull();
		assertThat(responseEntity.getStatusCode().is2xxSuccessful()).isTrue();
		var chatCompletion = responseEntity.getBody();
		assertThat(chatCompletion).isNotNull();
		assertThat(chatCompletion.choices()).hasSize(1);
		return chatCompletion.choices().get(0).message();
	}

	private static boolean hasToolCalls(ChatCompletionMessage message) {
		return message.toolCalls() != null && !message.toolCalls().isEmpty();
	}

	private static String extractTextContent(ChatCompletionMessage chatCompletionMessage) {
		return chatCompletionMessage.extractTextContent();
	}

	private static String extractThinkingTextContent(ChatCompletionMessage chatCompletionMessage) {
		return chatCompletionMessage.extractThinkingTextContent();
	}

	private static ChatCompletionRequest createChatCompletionRequest(List<ChatCompletionMessage> messages,
			String functionName) {
		// @formatter:off
		var parameters = Map.of(
				"type", "object",
				"properties", Map.of(),
				"additionalProperties", false
		);
		// @formatter:on
		var function = new FunctionTool.Function("Get information from external source.", functionName, parameters);
		var functionTool = new FunctionTool(FunctionTool.Type.FUNCTION, function);

		return new ChatCompletionRequest(messages, CITATION_MODEL, List.of(functionTool), ToolChoice.AUTO);
	}

	private static List<ChatCompletionMessage> createChatCompletionMessages(String functionName) {
		var systemChatCompletionMessage = new ChatCompletionMessage(
				"Answer the user by providing references to the source of the information using the tool available.",
				Role.SYSTEM);
		var userChatCompletionMessage = new ChatCompletionMessage("Who won the Nobel Prize in 2024?", Role.USER);
		var toolCallId = "3DHY8663m";
		var toolCall = new ToolCall(toolCallId, "function", new ChatCompletionFunction(functionName, "{}"), 0);
		var assistantChatCompletionMessage = new ChatCompletionMessage("", Role.ASSISTANT, null, List.of(toolCall));
		var referencesJsonString = extractReferencesAsJsonString();
		var toolChatCompletionMessage = new ChatCompletionMessage(referencesJsonString, Role.TOOL, functionName, null,
				toolCallId);

		return List.of(systemChatCompletionMessage, userChatCompletionMessage, assistantChatCompletionMessage,
				toolChatCompletionMessage);
	}

	private static String extractReferencesAsJsonString() {
		return new BasicJsonTester(MistralAiApiIT.class).from(new ClassPathResource("references.json")).getJson();
	}

	private static ChatCompletionRequest createChatCompletionRequest(MistralAiApi.ChatModel chatModel, boolean stream) {
		var reasoningEffort = ThinkingModelUtils.provideReasoningEffort(chatModel);
		var model = ThinkingModelUtils.provideChatModelValue(chatModel);
		var systemChatCompletionMessage = new ChatCompletionMessage(
				List.of(new TextChunk("You are a helpful assistant providing accurate short answers.")), Role.SYSTEM);
		var userChatCompletionMessage = new ChatCompletionMessage(
				"What is the first planet of the solar system based on the mass in descending order?", Role.USER);
		var chatCompletionMessages = List.of(systemChatCompletionMessage, userChatCompletionMessage);

		return new ChatCompletionRequest(model, chatCompletionMessages, null, null, 0.7, 1.0, null, null, null, null,
				stream, false, null, reasoningEffort, null, null);
	}

	private static boolean hasContent(List<ChatCompletionChunk> chatCompletionChunks,
			Function<ChatCompletionMessage, String> extractingContentFunction) {
		return chatCompletionChunks.stream()
			.map(ChatCompletionChunk::choices)
			.flatMap(List::stream)
			.map(ChatCompletionChunk.ChunkChoice::delta)
			.map(extractingContentFunction)
			.filter(Objects::nonNull)
			.anyMatch(Predicate.not(String::isEmpty));
	}

}
