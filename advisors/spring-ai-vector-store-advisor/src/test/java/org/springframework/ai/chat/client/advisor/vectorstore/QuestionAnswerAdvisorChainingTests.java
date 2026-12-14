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

package org.springframework.ai.chat.client.advisor.vectorstore;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests that several {@link QuestionAnswerAdvisor}s in one chain each search with the
 * user's question and build one prompt with all their documents.
 *
 * @author Musab Zafar
 */
class QuestionAnswerAdvisorChainingTests {

	private final List<Prompt> prompts = new ArrayList<>();

	private final ChatModel chatModel = new ChatModel() {

		@Override
		public ChatResponse call(Prompt prompt) {
			QuestionAnswerAdvisorChainingTests.this.prompts.add(prompt);
			return new ChatResponse(List.of(new Generation(new AssistantMessage("answer"))));
		}

		@Override
		public ChatOptions getOptions() {
			return ChatOptions.builder().build();
		}

	};

	@Test
	void eachAdvisorSearchesWithTheUserQuestion() {
		VectorStore first = store(Document.builder().id("a").text("Alpha facts").build());
		VectorStore second = store(Document.builder().id("b").text("Beta facts").build());

		chatClient(first, second).prompt().user("What is beta?").call().chatResponse();

		assertThat(searchQuery(first)).isEqualTo("What is beta?");
		assertThat(searchQuery(second)).isEqualTo("What is beta?");
	}

	@Test
	void promptHoldsTheQuestionOnceAndTheDocumentsOfAllAdvisors() {
		VectorStore first = store(Document.builder().id("a").text("Alpha facts").build());
		VectorStore second = store(Document.builder().id("b").text("Beta facts").build());

		ChatResponse response = chatClient(first, second).prompt().user("What is beta?").call().chatResponse();

		String userText = this.prompts.get(0).getUserMessage().getText();
		assertThat(userText).contains("Alpha facts").contains("Beta facts");
		assertThat(userText.split("What is beta\\?", -1)).hasSize(2);
		assertThat(userText).containsOnlyOnce("Context information is below");

		assertThat(response).isNotNull();
		List<Document> documents = response.getMetadata().get(QuestionAnswerAdvisor.RETRIEVED_DOCUMENTS);
		assertThat(documents).extracting(Document::getId).containsExactlyInAnyOrder("a", "b");
	}

	@Test
	void documentFoundByBothAdvisorsIsKeptOnce() {
		Document shared = Document.builder().id("shared").text("Shared facts").build();

		ChatResponse response = chatClient(store(shared), store(shared)).prompt()
			.user("question")
			.call()
			.chatResponse();

		assertThat(response).isNotNull();
		List<Document> documents = response.getMetadata().get(QuestionAnswerAdvisor.RETRIEVED_DOCUMENTS);
		assertThat(documents).extracting(Document::getId).containsExactly("shared");
	}

	@Test
	void singleAdvisorPromptIsUnchanged() {
		VectorStore only = store(Document.builder().id("a").text("Alpha facts").build());

		ChatClient.builder(this.chatModel)
			.defaultAdvisors(QuestionAnswerAdvisor.builder(only).build())
			.build()
			.prompt()
			.user("What is alpha?")
			.call()
			.chatResponse();

		assertThat(searchQuery(only)).isEqualTo("What is alpha?");
		assertThat(this.prompts.get(0).getUserMessage().getText()).startsWith("What is alpha?").contains("Alpha facts");
	}

	private ChatClient chatClient(VectorStore first, VectorStore second) {
		return ChatClient.builder(this.chatModel)
			.defaultAdvisors(QuestionAnswerAdvisor.builder(first).build(),
					QuestionAnswerAdvisor.builder(second).build())
			.build();
	}

	private static VectorStore store(Document document) {
		VectorStore vectorStore = mock(VectorStore.class);
		when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of(document));
		return vectorStore;
	}

	private static String searchQuery(VectorStore vectorStore) {
		ArgumentCaptor<SearchRequest> captor = ArgumentCaptor.forClass(SearchRequest.class);
		verify(vectorStore).similaritySearch(captor.capture());
		return captor.getValue().getQuery();
	}

}
