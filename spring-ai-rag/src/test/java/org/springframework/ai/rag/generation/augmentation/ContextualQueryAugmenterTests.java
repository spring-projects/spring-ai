/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.rag.generation.augmentation;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.document.Document;
import org.springframework.ai.rag.Query;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ContextualQueryAugmenter}.
 *
 * @author Thomas Vitale
 */
class ContextualQueryAugmenterTests {

	@Test
	void whenPromptHasMissingContextPlaceholderThenThrow() {
		PromptTemplate customPromptTemplate = new PromptTemplate("You are the boss. Query: {query}");
		assertThatThrownBy(() -> ContextualQueryAugmenter.builder().promptTemplate(customPromptTemplate).build())
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("The following placeholders must be present in the prompt template")
			.hasMessageContaining("context");
	}

	@Test
	void whenPromptHasMissingQueryPlaceholderThenThrow() {
		PromptTemplate customPromptTemplate = new PromptTemplate("You are the boss. Context: {context}");
		assertThatThrownBy(() -> ContextualQueryAugmenter.builder().promptTemplate(customPromptTemplate).build())
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("The following placeholders must be present in the prompt template")
			.hasMessageContaining("query");
	}

	@Test
	void whenQueryIsNullThenThrow() {
		QueryAugmenter augmenter = ContextualQueryAugmenter.builder().build();
		assertThatThrownBy(() -> augmenter.augment(null, List.of())).isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("query cannot be null");
	}

	@Test
	void whenDocumentsIsNullThenThrow() {
		QueryAugmenter augmenter = ContextualQueryAugmenter.builder().build();
		Query query = new Query("test query");
		assertThatThrownBy(() -> augmenter.augment(query, null)).isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("documents cannot be null");
	}

	@Test
	void whenDocumentsIsEmptyAndAllowEmptyContextThenReturnOriginalQuery() {
		QueryAugmenter augmenter = ContextualQueryAugmenter.builder().allowEmptyContext(true).build();
		Query query = new Query("test query");
		Query augmentedQuery = augmenter.augment(query, List.of());
		assertThat(augmentedQuery).isEqualTo(query);
	}

	@Test
	void whenDocumentsIsEmptyAndNotAllowEmptyContextThenReturnAugmentedQueryWithCustomTemplate() {
		PromptTemplate emptyContextPromptTemplate = new PromptTemplate("No context available.");
		QueryAugmenter augmenter = ContextualQueryAugmenter.builder()
			.emptyContextPromptTemplate(emptyContextPromptTemplate)
			.build();
		Query query = new Query("test query");
		Query augmentedQuery = augmenter.augment(query, List.of());
		assertThat(augmentedQuery.text()).isEqualTo(emptyContextPromptTemplate.getTemplate());
	}

	@Test
	void whenDocumentsAreProvidedThenReturnAugmentedQueryWithCustomTemplate() {
		PromptTemplate promptTemplate = new PromptTemplate("""
				Context:
				{context}

				Query:
				{query}
				""");
		QueryAugmenter augmenter = ContextualQueryAugmenter.builder().promptTemplate(promptTemplate).build();
		Query query = new Query("test query");
		List<Document> documents = List.of(new Document("content1", Map.of()), new Document("content2", Map.of()));
		Query augmentedQuery = augmenter.augment(query, documents);
		assertThat(augmentedQuery.text()).isEqualToIgnoringNewLines("""
				Context:
				content1
				content2

				Query:
				test query
				""");
	}

}
