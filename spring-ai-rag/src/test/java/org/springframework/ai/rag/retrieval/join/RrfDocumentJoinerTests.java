/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.rag.retrieval.join;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import org.springframework.ai.document.Document;
import org.springframework.ai.rag.Query;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/**
 * Unit tests for {@link RrfDocumentJoiner}.
 */
class RrfDocumentJoinerTests {

	@Test
	void whenRankConstantIsNotPositiveThenThrow() {
		assertThatThrownBy(() -> new RrfDocumentJoiner(0)).isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("rankConstant must be greater than 0");
		assertThatThrownBy(() -> RrfDocumentJoiner.builder().rankConstant(-5).build())
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("rankConstant must be greater than 0");
	}

	@Test
	void whenDocumentsForQueryIsNullThenThrow() {
		DocumentJoiner documentJoiner = new RrfDocumentJoiner();
		assertThatThrownBy(() -> documentJoiner.apply(null)).isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("documentsForQuery cannot be null");
	}

	@Test
	void whenDocumentsForQueryContainsNullKeysThenThrow() {
		DocumentJoiner documentJoiner = new RrfDocumentJoiner();
		var documentsForQuery = new HashMap<Query, List<List<Document>>>();
		documentsForQuery.put(null, List.of());
		assertThatThrownBy(() -> documentJoiner.apply(documentsForQuery)).isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("documentsForQuery cannot contain null keys");
	}

	@Test
	void whenDocumentsForQueryContainsNullValuesThenThrow() {
		DocumentJoiner documentJoiner = new RrfDocumentJoiner();
		var documentsForQuery = new HashMap<Query, List<List<Document>>>();
		documentsForQuery.put(new Query("test"), null);
		assertThatThrownBy(() -> documentJoiner.apply(documentsForQuery)).isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("documentsForQuery cannot contain null values");
	}

	@Test
	void whenDocumentsForQueryIsEmptyThenReturnEmptyList() {
		DocumentJoiner documentJoiner = new RrfDocumentJoiner();
		List<Document> result = documentJoiner.join(Map.of());
		assertThat(result).isEmpty();
	}

	@Test
	void shouldRankDocumentsUsingReciprocalRankFusion() {
		DocumentJoiner documentJoiner = RrfDocumentJoiner.builder().rankConstant(60).build();
		var documentsForQuery = new LinkedHashMap<Query, List<List<Document>>>();
		documentsForQuery.put(new Query("query1"),
				List.of(List.of(new Document("1", "Content 1", Map.of()), new Document("2", "Content 2", Map.of()))));
		documentsForQuery.put(new Query("query2"),
				List.of(List.of(new Document("2", "Content 2", Map.of()), new Document("3", "Content 3", Map.of()))));

		List<Document> result = documentJoiner.join(documentsForQuery);

		assertThat(result).extracting(Document::getId).containsExactly("2", "1", "3");
		assertThat(result.get(0).getScore()).isCloseTo(1.0 / 62 + 1.0 / 61, within(1e-12));
		assertThat(result.get(1).getScore()).isCloseTo(1.0 / 61, within(1e-12));
		assertThat(result.get(2).getScore()).isCloseTo(1.0 / 62, within(1e-12));
	}

	@Test
	void shouldFuseScoresAcrossMultipleSourcesForSameQuery() {
		DocumentJoiner documentJoiner = new RrfDocumentJoiner(10);
		var documentsForQuery = new LinkedHashMap<Query, List<List<Document>>>();
		documentsForQuery.put(new Query("query1"),
				List.of(List.of(new Document("1", "Content 1", Map.of()), new Document("2", "Content 2", Map.of())),
						List.of(new Document("2", "Content 2", Map.of()), new Document("3", "Content 3", Map.of()))));

		List<Document> result = documentJoiner.join(documentsForQuery);

		assertThat(result).extracting(Document::getId).containsExactly("2", "1", "3");
		assertThat(result.get(0).getScore()).isCloseTo(1.0 / 12 + 1.0 / 11, within(1e-12));
	}

	@Test
	void shouldNotDoubleCountDuplicateWithinSameRankedList() {
		DocumentJoiner documentJoiner = new RrfDocumentJoiner(10);
		var documentsForQuery = new LinkedHashMap<Query, List<List<Document>>>();
		documentsForQuery.put(new Query("query1"), List.of(List.of(new Document("1", "Content 1", Map.of()),
				new Document("1", "Duplicate Content 1", Map.of()), new Document("2", "Content 2", Map.of()))));

		List<Document> result = documentJoiner.join(documentsForQuery);

		assertThat(result).hasSize(2);
		assertThat(result).extracting(Document::getId).containsExactly("1", "2");
		assertThat(result.get(0).getText()).isEqualTo("Content 1");
		assertThat(result.get(0).getScore()).isCloseTo(1.0 / 11, within(1e-12));
		assertThat(result.get(1).getScore()).isCloseTo(1.0 / 12, within(1e-12));
	}

	@Test
	void shouldNotMutateOriginalDocumentAndPreserveMetadata() {
		Document original = Document.builder().id("1").text("Content 1").metadata("source", "wiki").score(0.95).build();
		DocumentJoiner documentJoiner = new RrfDocumentJoiner(60);

		List<Document> result = documentJoiner.join(Map.of(new Query("query1"), List.of(List.of(original))));

		assertThat(result).hasSize(1);
		assertThat(result.get(0)).isNotSameAs(original);
		assertThat(result.get(0).getMetadata()).containsEntry("source", "wiki");
		assertThat(result.get(0).getScore()).isCloseTo(1.0 / 61, within(1e-12));
		assertThat(original.getScore()).isEqualTo(0.95);
	}

	@Test
	void shouldUseFirstOccurrenceWhenDuplicateAppearsAcrossLists() {
		Document first = Document.builder().id("1").text("First text").metadata("origin", "list1").build();
		Document second = Document.builder().id("1").text("Second text").metadata("origin", "list2").build();
		DocumentJoiner documentJoiner = new RrfDocumentJoiner(60);

		var documentsForQuery = new LinkedHashMap<Query, List<List<Document>>>();
		documentsForQuery.put(new Query("query1"), List.of(List.of(first)));
		documentsForQuery.put(new Query("query2"), List.of(List.of(second)));

		List<Document> result = documentJoiner.join(documentsForQuery);

		assertThat(result).hasSize(1);
		assertThat(result.get(0).getText()).isEqualTo("First text");
		assertThat(result.get(0).getMetadata()).containsEntry("origin", "list1");
		assertThat(result.get(0).getScore()).isCloseTo(2.0 / 61, within(1e-12));
	}

}
