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

package org.springframework.ai.integration.tests.tool;

import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import reactor.core.publisher.Flux;

import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.integration.tests.TestApplication;
import org.springframework.ai.integration.tests.tool.domain.Author;
import org.springframework.ai.integration.tests.tool.domain.Book;
import org.springframework.ai.integration.tests.tool.domain.BookService;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.model.tool.ToolExecutionResult;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link ToolCallingManager}.
 *
 * @author Thomas Vitale
 */
@SpringBootTest(classes = TestApplication.class)
@EnabledIfEnvironmentVariable(named = "OPENAI_API_KEY", matches = ".+")
public class ToolCallingManagerIT {

	private final Tools tools = new Tools();

	private final ToolCallingManager toolCallingManager = ToolCallingManager.builder().build();

	@Autowired
	OpenAiChatModel openAiChatModel;

	@Test
	void explicitToolCallingExecutionWithNewOptions() {
		OpenAiChatOptions chatOptions = OpenAiChatOptions.builder()
			.toolCallbacks(ToolCallbacks.from(this.tools))
			.build();
		Prompt prompt = new Prompt(
				new UserMessage("What books written by %s are available in the library?".formatted("J.R.R. Tolkien")),
				chatOptions);
		runExplicitToolCallingExecutionWithOptions(chatOptions, prompt);
	}

	@Test
	void explicitToolCallingExecutionWithNewOptionsStream() {
		OpenAiChatOptions chatOptions = OpenAiChatOptions.builder()
			.toolCallbacks(ToolCallbacks.from(this.tools))
			.build();
		Prompt prompt = new Prompt(new UserMessage("What books written by %s, %s, and %s are available in the library?"
			.formatted("J.R.R. Tolkien", "Philip Pullman", "C.S. Lewis")), chatOptions);
		runExplicitToolCallingExecutionWithOptionsStream(chatOptions, prompt);
	}

	private void runExplicitToolCallingExecutionWithOptions(OpenAiChatOptions chatOptions, Prompt prompt) {
		ChatResponse chatResponse = this.openAiChatModel.call(prompt);

		assertThat(chatResponse).isNotNull();
		assertThat(chatResponse.hasToolCalls()).isTrue();

		ToolExecutionResult toolExecutionResult = this.toolCallingManager.executeToolCalls(prompt, chatResponse);

		assertThat(toolExecutionResult.conversationHistory()).isNotEmpty();
		assertThat(toolExecutionResult.conversationHistory().stream().anyMatch(m -> m instanceof ToolResponseMessage))
			.isTrue();

		Prompt secondPrompt = new Prompt(toolExecutionResult.conversationHistory(), chatOptions);

		ChatResponse secondChatResponse = this.openAiChatModel.call(secondPrompt);

		assertThat(secondChatResponse).isNotNull();
		assertThat(secondChatResponse.getResult().getOutput().getText()).isNotEmpty()
			.containsIgnoringCase("The Hobbit")
			.containsIgnoringCase("The Lord of The Rings")
			.containsIgnoringCase("The Silmarillion");
	}

	private void runExplicitToolCallingExecutionWithOptionsStream(OpenAiChatOptions chatOptions, Prompt prompt) {
		String joinedTextResponse = this.openAiChatModel.stream(prompt).flatMap(response -> {
			if (response.hasToolCalls()) {
				ToolExecutionResult toolExecutionResult = this.toolCallingManager.executeToolCalls(prompt, response);

				assertThat(toolExecutionResult.conversationHistory()).isNotEmpty();
				assertThat(toolExecutionResult.conversationHistory()
					.stream()
					.anyMatch(m -> m instanceof ToolResponseMessage)).isTrue();

				Prompt secondPrompt = new Prompt(toolExecutionResult.conversationHistory(), chatOptions);
				return this.openAiChatModel.stream(secondPrompt);
			}
			return Flux.just(response);
		})
			.mapNotNull(it -> (it.getResult() == null || it.getResult().getOutput() == null) ? null
					: it.getResult().getOutput().getText())
			.collect(Collectors.joining())
			.block();

		assertThat(joinedTextResponse).isNotNull();
		assertThat(joinedTextResponse).isNotEmpty()
			.containsIgnoringCase("His Dark Materials")
			.containsIgnoringCase("The Lion, the Witch and the Wardrob")
			.containsIgnoringCase("The Hobbit")
			.containsIgnoringCase("The Lord of The Rings")
			.containsIgnoringCase("The Silmarillion");
	}

	static class Tools {

		private final BookService bookService = new BookService();

		@Tool(description = "Get the list of books written by the given author available in the library")
		List<Book> booksByAuthor(String author) {
			return this.bookService.getBooksByAuthor(new Author(author));
		}

	}

}
