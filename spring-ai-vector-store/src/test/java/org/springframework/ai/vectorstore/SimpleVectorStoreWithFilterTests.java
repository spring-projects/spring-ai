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

package org.springframework.ai.vectorstore;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.CleanupMode;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.filter.Filter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.ai.vectorstore.filter.Filter.ExpressionType.AND;
import static org.springframework.ai.vectorstore.filter.Filter.ExpressionType.EQ;
import static org.springframework.ai.vectorstore.filter.Filter.ExpressionType.GTE;
import static org.springframework.ai.vectorstore.filter.Filter.ExpressionType.LTE;

/**
 * @author Jemin Huh
 */
class SimpleVectorStoreWithFilterTests {

	@TempDir(cleanup = CleanupMode.ON_SUCCESS)
	Path tempDir;

	private SimpleVectorStore vectorStore;

	private EmbeddingModel mockEmbeddingModel;

	@BeforeEach
	void setUp() {
		this.mockEmbeddingModel = mock(EmbeddingModel.class);
		when(this.mockEmbeddingModel.dimensions()).thenReturn(3);
		when(this.mockEmbeddingModel.embed(any(String.class))).thenReturn(new float[] { 0.1f, 0.2f, 0.3f });
		when(this.mockEmbeddingModel.embed(any(Document.class))).thenReturn(new float[] { 0.1f, 0.2f, 0.3f });
		this.vectorStore = SimpleVectorStore.builder(this.mockEmbeddingModel).build();
	}

	@ParameterizedTest
	@CsvSource({ "==, second", "!=, first", ">, second", ">=, second", "<, first", "<=, first", "in, second",
			"nin, first" })
	void shouldDistinguishAdjacentLargeIntegersInFilters(String operator, String expectedId) {
		long first = 9007199254740992L;
		long second = first + 1;
		this.vectorStore.add(List.of(new Document("first", "first document", Map.of("recordId", first)),
				new Document("second", "second document", Map.of("recordId", second))));
		long value = switch (operator) {
			case ">", "<=" -> first;
			default -> second;
		};
		String operand = (operator.equals("in") || operator.equals("nin")) ? "[" + value + "]" : Long.toString(value);

		List<Document> results = this.vectorStore.similaritySearch(SearchRequest.builder()
			.query("document")
			.filterExpression("recordId " + operator + " " + operand)
			.build());

		assertThat(results).extracting(Document::getId).containsExactly(expectedId);
	}

	@ParameterizedTest
	@ValueSource(longs = { 9007199254740992L, -9007199254740993L, Long.MIN_VALUE, Long.MAX_VALUE - 1 })
	void shouldDeleteOnlyTheDocumentMatchingALargeInteger(long recordId) {
		this.vectorStore.add(List.of(new Document("first", "first document", Map.of("recordId", recordId)),
				new Document("second", "second document", Map.of("recordId", recordId + 1))));

		this.vectorStore.delete("recordId == " + recordId);

		assertThat(this.vectorStore.similaritySearch("document")).extracting(Document::getId).containsExactly("second");
	}

	@Test
	void shouldAddAndRetrieveDocumentWithFilter() {
		Document doc = Document.builder()
			.id("1")
			.text("test content")
			.metadata(Map.of("country", "BG", "year", 2020, "activationDate", "1970-01-01T00:00:02Z"))
			.build();

		this.vectorStore.add(List.of(doc));

		List<Document> results = this.vectorStore.similaritySearch(
				SearchRequest.builder().query("test content").filterExpression("country == 'BG'").build());
		assertThat(results).hasSize(1).first().satisfies(result -> {
			assertThat(result.getId()).isEqualTo("1");
			assertThat(result.getText()).isEqualTo("test content");
			assertThat(result.getMetadata()).hasSize(4);
			assertThat(result.getMetadata()).containsEntry("distance", 2.220446049250313E-16);
		});

		results = this.vectorStore.similaritySearch(
				SearchRequest.builder().query("test content").filterExpression("country == 'KR'").build());
		assertThat(results).hasSize(0);

		results = this.vectorStore.similaritySearch(SearchRequest.builder()
			.query("test content")
			.filterExpression("country == 'BG' && year == 2020")
			.build());
		assertThat(results).hasSize(1).first().satisfies(result -> {
			assertThat(result.getId()).isEqualTo("1");
			assertThat(result.getText()).isEqualTo("test content");
			assertThat(result.getMetadata()).hasSize(4);
			assertThat(result.getMetadata()).containsEntry("distance", 2.220446049250313E-16);
		});

		results = this.vectorStore.similaritySearch(SearchRequest.builder()
			.query("test content")
			.filterExpression("country == 'BG' && year == 2024")
			.build());
		assertThat(results).hasSize(0);

		results = this.vectorStore.similaritySearch(
				SearchRequest.builder().query("test content").filterExpression("country in ['BG', 'NL']").build());
		assertThat(results).hasSize(1).first().satisfies(result -> {
			assertThat(result.getId()).isEqualTo("1");
			assertThat(result.getText()).isEqualTo("test content");
			assertThat(result.getMetadata()).hasSize(4);
			assertThat(result.getMetadata()).containsEntry("distance", 2.220446049250313E-16);
		});

		results = this.vectorStore.similaritySearch(
				SearchRequest.builder().query("test content").filterExpression("country in ['KR', 'NL']").build());
		assertThat(results).hasSize(0);

		results = this.vectorStore.similaritySearch(SearchRequest.builder()
			.query("test content")
			.filterExpression(
					new Filter.Expression(EQ, new Filter.Key("activationDate"), new Filter.Value(new Date(2000))))
			.build());
		assertThat(results).hasSize(1).first().satisfies(result -> {
			assertThat(result.getId()).isEqualTo("1");
			assertThat(result.getText()).isEqualTo("test content");
			assertThat(result.getMetadata()).hasSize(4);
			assertThat(result.getMetadata()).containsEntry("distance", 2.220446049250313E-16);
		});

		results = this.vectorStore.similaritySearch(SearchRequest.builder()
			.query("test content")
			.filterExpression(
					new Filter.Expression(EQ, new Filter.Key("activationDate"), new Filter.Value(new Date(3000))))
			.build());
		assertThat(results).hasSize(0);

	}

	@Test
	void shouldAddMultipleDocumentsWithFilter() {
		List<Document> docs = Arrays.asList(
				Document.builder()
					.id("1")
					.text("first")
					.metadata(Map.of("country", "BG", "year", 2020, "activationDate", "1970-01-01T00:00:02Z"))
					.build(),
				Document.builder()
					.id("2")
					.text("second")
					.metadata(Map.of("country", "KR", "year", 2022, "activationDate", "1970-01-01T00:00:03Z"))
					.build());

		this.vectorStore.add(docs);

		List<Document> results = this.vectorStore.similaritySearch("first");
		assertThat(results).hasSize(2).extracting(Document::getId).containsExactlyInAnyOrder("1", "2");

		results = this.vectorStore
			.similaritySearch(SearchRequest.builder().query("first").filterExpression("country == 'BG'").build());
		assertThat(results).hasSize(1).first().satisfies(result -> {
			assertThat(result.getId()).isEqualTo("1");
			assertThat(result.getText()).isEqualTo("first");
			assertThat(result.getMetadata()).hasSize(4);
			assertThat(result.getMetadata()).containsEntry("distance", 2.220446049250313E-16);
		});

		results = this.vectorStore
			.similaritySearch(SearchRequest.builder().query("first").filterExpression("country == 'NL'").build());
		assertThat(results).hasSize(0);

		results = this.vectorStore.similaritySearch(
				SearchRequest.builder().query("first").filterExpression("country == 'BG' && year == 2020").build());
		assertThat(results).hasSize(1).first().satisfies(result -> {
			assertThat(result.getId()).isEqualTo("1");
			assertThat(result.getText()).isEqualTo("first");
			assertThat(result.getMetadata()).hasSize(4);
			assertThat(result.getMetadata()).containsEntry("distance", 2.220446049250313E-16);
		});

		results = this.vectorStore.similaritySearch(
				SearchRequest.builder().query("first").filterExpression("country == 'KR' && year == 2022").build());
		assertThat(results).hasSize(1).first().satisfies(result -> {
			assertThat(result.getId()).isEqualTo("2");
			assertThat(result.getText()).isEqualTo("second");
			assertThat(result.getMetadata()).hasSize(4);
			assertThat(result.getMetadata()).containsEntry("distance", 2.220446049250313E-16);
		});

		results = this.vectorStore.similaritySearch(SearchRequest.builder()
			.query("test content")
			.filterExpression("country == 'KR' && year == 2024")
			.build());
		assertThat(results).hasSize(0);

		results = this.vectorStore.similaritySearch(
				SearchRequest.builder().query("first").filterExpression("country in ['BG', 'NL']").build());
		assertThat(results).hasSize(1).first().satisfies(result -> {
			assertThat(result.getId()).isEqualTo("1");
			assertThat(result.getText()).isEqualTo("first");
			assertThat(result.getMetadata()).hasSize(4);
			assertThat(result.getMetadata()).containsEntry("distance", 2.220446049250313E-16);
		});

		results = this.vectorStore.similaritySearch(
				SearchRequest.builder().query("first").filterExpression("country in ['KR', 'NL']").build());
		assertThat(results).hasSize(1);

		results = this.vectorStore.similaritySearch(SearchRequest.builder()
			.query("first")
			.filterExpression(
					new Filter.Expression(EQ, new Filter.Key("activationDate"), new Filter.Value(new Date(2000))))
			.build());
		assertThat(results).hasSize(1).first().satisfies(result -> {
			assertThat(result.getId()).isEqualTo("1");
			assertThat(result.getText()).isEqualTo("first");
			assertThat(result.getMetadata()).hasSize(4);
			assertThat(result.getMetadata()).containsEntry("distance", 2.220446049250313E-16);
		});

		results = this.vectorStore.similaritySearch(SearchRequest.builder()
			.query("first")
			.filterExpression(new Filter.Expression(AND,
					new Filter.Expression(GTE, new Filter.Key("activationDate"), new Filter.Value(new Date(2000))),
					new Filter.Expression(LTE, new Filter.Key("activationDate"), new Filter.Value(new Date(3000)))))
			.build());
		assertThat(results).hasSize(2).first().satisfies(result -> {
			assertThat(result.getId()).isEqualTo("1");
			assertThat(result.getText()).isEqualTo("first");
			assertThat(result.getMetadata()).hasSize(4);
			assertThat(result.getMetadata()).containsEntry("distance", 2.220446049250313E-16);
		});

		results = this.vectorStore.similaritySearch(SearchRequest.builder()
			.query("test content")
			.filterExpression(
					new Filter.Expression(EQ, new Filter.Key("activationDate"), new Filter.Value(new Date(3000))))
			.build());
		assertThat(results).hasSize(1);
	}

	@Test
	void shouldFilterByStringEquality() {
		Document doc = Document.builder()
			.id("1")
			.text("sample content")
			.metadata(Map.of("category", "category1"))
			.build();

		this.vectorStore.add(List.of(doc));

		List<Document> results = this.vectorStore.similaritySearch(
				SearchRequest.builder().query("sample").filterExpression("category == 'category1'").build());

		assertThat(results).hasSize(1);
		assertThat(results.get(0).getId()).isEqualTo("1");
	}

	@Test
	void shouldFilterByNumericEquality() {
		Document doc = Document.builder().id("1").text("item description").metadata(Map.of("value", 1)).build();

		this.vectorStore.add(List.of(doc));

		List<Document> results = this.vectorStore
			.similaritySearch(SearchRequest.builder().query("item").filterExpression("value == 1").build());

		assertThat(results).hasSize(1);
		assertThat(results.get(0).getMetadata()).containsEntry("value", 1);
	}

	@Test
	void shouldFilterWithInCondition() {
		Document doc1 = Document.builder().id("1").text("entry").metadata(Map.of("status", "active")).build();
		Document doc2 = Document.builder().id("2").text("entry").metadata(Map.of("status", "inactive")).build();

		this.vectorStore.add(List.of(doc1, doc2));

		List<Document> results = this.vectorStore.similaritySearch(
				SearchRequest.builder().query("entry").filterExpression("status in ['active', 'pending']").build());

		assertThat(results).hasSize(1);
		assertThat(results.get(0).getId()).isEqualTo("1");
	}

	@Test
	void shouldFilterByNumericRange() {
		List<Document> docs = Arrays.asList(
				Document.builder().id("1").text("entity").metadata(Map.of("value", 1)).build(),
				Document.builder().id("2").text("entity").metadata(Map.of("value", 2)).build(),
				Document.builder().id("3").text("entity").metadata(Map.of("value", 3)).build());

		this.vectorStore.add(docs);

		List<Document> results = this.vectorStore.similaritySearch(
				SearchRequest.builder().query("entity").filterExpression("value >= 1 && value <= 1").build());

		assertThat(results).hasSize(1);
		assertThat(results.get(0).getId()).isEqualTo("1");
	}

	@Test
	void shouldReturnEmptyResultsWhenNoDocumentsMatchFilter() {
		Document doc = Document.builder().id("1").text("test").metadata(Map.of("type", "document")).build();

		this.vectorStore.add(List.of(doc));

		List<Document> results = this.vectorStore
			.similaritySearch(SearchRequest.builder().query("test").filterExpression("type == 'image'").build());

		assertThat(results).isEmpty();
	}

	@Test
	void shouldFilterByBooleanValue() {
		List<Document> docs = Arrays.asList(
				Document.builder().id("1").text("instance").metadata(Map.of("enabled", true)).build(),
				Document.builder().id("2").text("instance").metadata(Map.of("enabled", false)).build());

		this.vectorStore.add(docs);

		List<Document> results = this.vectorStore
			.similaritySearch(SearchRequest.builder().query("instance").filterExpression("enabled == true").build());

		assertThat(results).hasSize(1);
		assertThat(results.get(0).getId()).isEqualTo("1");
	}

	@Test
	void shouldFilterByNotEqual() {
		List<Document> docs = Arrays.asList(
				Document.builder().id("1").text("item").metadata(Map.of("classification", "typeA")).build(),
				Document.builder().id("2").text("item").metadata(Map.of("classification", "typeB")).build());

		this.vectorStore.add(docs);

		List<Document> results = this.vectorStore.similaritySearch(
				SearchRequest.builder().query("item").filterExpression("classification != 'typeB'").build());

		assertThat(results).hasSize(1);
		assertThat(results.get(0).getId()).isEqualTo("1");
	}

}
