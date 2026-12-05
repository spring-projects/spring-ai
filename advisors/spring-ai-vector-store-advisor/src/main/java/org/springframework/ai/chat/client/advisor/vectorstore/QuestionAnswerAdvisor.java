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
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;

import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.AdvisorChain;
import org.springframework.ai.chat.client.advisor.api.BaseAdvisor;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.filter.FilterExpressionTextParser;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

/**
 * Context for the question is retrieved from a Vector Store and added to the prompt's
 * user text.
 *
 * @author Christian Tzolov
 * @author Timo Salm
 * @author Ilayaperumal Gopinathan
 * @author Thomas Vitale
 * @author Yanming Zhou
 * @since 1.0.0
 */
public class QuestionAnswerAdvisor implements BaseAdvisor {

	public static final String RETRIEVED_DOCUMENTS = "qa_retrieved_documents";

	public static final String FILTER_EXPRESSION = "qa_filter_expression";

	private static final String ORIGINAL_QUERY = "qa_original_query";

	private static final PromptTemplate DEFAULT_PROMPT_TEMPLATE = new PromptTemplate("""
			{query}

			Context information is below, surrounded by ---------------------

			---------------------
			{question_answer_context}
			---------------------

			Given the context and provided history information and not prior knowledge,
			reply to the user comment. If the answer is not in the context, inform
			the user that you can't answer the question.
			""");

	private static final int DEFAULT_ORDER = 0;

	private final VectorStore vectorStore;

	private final PromptTemplate promptTemplate;

	private final SearchRequest searchRequest;

	private final Scheduler scheduler;

	private final int order;

	QuestionAnswerAdvisor(VectorStore vectorStore, SearchRequest searchRequest, @Nullable PromptTemplate promptTemplate,
			@Nullable Scheduler scheduler, int order) {
		Assert.notNull(vectorStore, "vectorStore cannot be null");
		Assert.notNull(searchRequest, "searchRequest cannot be null");

		this.vectorStore = vectorStore;
		this.searchRequest = searchRequest;
		this.promptTemplate = promptTemplate != null ? promptTemplate : DEFAULT_PROMPT_TEMPLATE;
		this.scheduler = scheduler != null ? scheduler : BaseAdvisor.DEFAULT_SCHEDULER;
		this.order = order;
	}

	public static Builder builder(VectorStore vectorStore) {
		return new Builder(vectorStore);
	}

	@Override
	public int getOrder() {
		return this.order;
	}

	@Override
	public ChatClientRequest before(ChatClientRequest chatClientRequest, AdvisorChain advisorChain) {
		String query = originalQuery(chatClientRequest);

		// 1. Search for similar documents in the vector store.
		var searchRequestBuilder = SearchRequest.from(this.searchRequest).query(query);

		var filterExpr = doGetFilterExpression(chatClientRequest.context());
		if (filterExpr != null) {
			searchRequestBuilder.filterExpression(filterExpr);
		}

		var searchRequestToUse = searchRequestBuilder.build();

		List<Document> documents = mergeWithEarlierDocuments(chatClientRequest.context(),
				this.vectorStore.similaritySearch(searchRequestToUse));

		// 2. Create the context from the documents.
		Map<String, Object> context = new HashMap<>(chatClientRequest.context());
		context.put(RETRIEVED_DOCUMENTS, documents);
		context.put(ORIGINAL_QUERY, query);

		String documentContext = documents.stream()
			.map(Document::getText)
			.collect(Collectors.joining(System.lineSeparator()));

		// 3. Augment the user prompt with the document context.
		String augmentedUserText = this.promptTemplate
			.render(Map.of("query", query, "question_answer_context", documentContext));

		// 4. Update ChatClientRequest with augmented prompt.
		return chatClientRequest.mutate()
			.prompt(chatClientRequest.prompt().augmentUserMessage(augmentedUserText))
			.context(context)
			.build();
	}

	private static String originalQuery(ChatClientRequest chatClientRequest) {
		if (chatClientRequest.context().get(ORIGINAL_QUERY) instanceof String query) {
			return query;
		}
		return Objects.requireNonNullElse(chatClientRequest.prompt().getUserMessage().getText(), "");
	}

	private static List<Document> mergeWithEarlierDocuments(Map<String, @Nullable Object> context,
			List<Document> documents) {
		if (!(context.get(ORIGINAL_QUERY) instanceof String)
				|| !(context.get(RETRIEVED_DOCUMENTS) instanceof List<?> earlier) || earlier.isEmpty()) {
			return documents;
		}
		Map<String, Document> merged = new LinkedHashMap<>();
		for (Object document : earlier) {
			if (document instanceof Document earlierDocument) {
				merged.putIfAbsent(earlierDocument.getId(), earlierDocument);
			}
		}
		for (Document document : documents) {
			merged.putIfAbsent(document.getId(), document);
		}
		return new ArrayList<>(merged.values());
	}

	@Override
	public ChatClientResponse after(ChatClientResponse chatClientResponse, AdvisorChain advisorChain) {
		ChatResponse.Builder chatResponseBuilder = ChatResponse.builder();
		if (chatClientResponse.chatResponse() != null) {
			chatResponseBuilder.from(chatClientResponse.chatResponse());
		}
		if (chatClientResponse.context().get(RETRIEVED_DOCUMENTS) != null) {
			chatResponseBuilder.metadata(RETRIEVED_DOCUMENTS, chatClientResponse.context().get(RETRIEVED_DOCUMENTS));
		}
		return ChatClientResponse.builder()
			.chatResponse(chatResponseBuilder.build())
			.context(chatClientResponse.context())
			.build();
	}

	protected Filter.@Nullable Expression doGetFilterExpression(Map<String, @Nullable Object> context) {
		Object ctxFilterExpr = context.get(FILTER_EXPRESSION);
		if (ctxFilterExpr == null || !StringUtils.hasText(ctxFilterExpr.toString())) {
			return this.searchRequest.getFilterExpression();
		}
		return new FilterExpressionTextParser().parse(ctxFilterExpr.toString());
	}

	@Override
	public Scheduler getScheduler() {
		return this.scheduler;
	}

	public static final class Builder {

		private final VectorStore vectorStore;

		private SearchRequest searchRequest = SearchRequest.builder().build();

		private @Nullable PromptTemplate promptTemplate;

		private @Nullable Scheduler scheduler;

		private int order = DEFAULT_ORDER;

		private Builder(VectorStore vectorStore) {
			Assert.notNull(vectorStore, "The vectorStore must not be null!");
			this.vectorStore = vectorStore;
		}

		public Builder promptTemplate(PromptTemplate promptTemplate) {
			Assert.notNull(promptTemplate, "promptTemplate cannot be null");
			this.promptTemplate = promptTemplate;
			return this;
		}

		public Builder searchRequest(SearchRequest searchRequest) {
			Assert.notNull(searchRequest, "The searchRequest must not be null!");
			this.searchRequest = searchRequest;
			return this;
		}

		public Builder protectFromBlocking(boolean protectFromBlocking) {
			this.scheduler = protectFromBlocking ? BaseAdvisor.DEFAULT_SCHEDULER : Schedulers.immediate();
			return this;
		}

		public Builder scheduler(Scheduler scheduler) {
			this.scheduler = scheduler;
			return this;
		}

		public Builder order(int order) {
			this.order = order;
			return this;
		}

		public QuestionAnswerAdvisor build() {
			return new QuestionAnswerAdvisor(this.vectorStore, this.searchRequest, this.promptTemplate, this.scheduler,
					this.order);
		}

	}

}
