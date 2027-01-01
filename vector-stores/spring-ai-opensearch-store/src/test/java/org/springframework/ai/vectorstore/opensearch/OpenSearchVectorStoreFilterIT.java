/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.opensearch;

import java.io.IOException;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.apache.hc.core5.http.HttpHost;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch._types.OpenSearchException;
import org.opensearch.client.transport.httpclient5.ApacheHttpClient5TransportBuilder;
import org.opensearch.testcontainers.OpenSearchContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import org.springframework.ai.document.Document;
import org.springframework.ai.test.vectorstore.FixedDimensionEmbeddingModel;
import org.springframework.ai.vectorstore.SearchRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifies how string values in filter expressions match metadata indexed with the
 * default dynamic mapping, which analyzes strings.
 * <p>
 * All documents share the same embedding, so only the filter decides what is returned.
 *
 * @since 2.1.2
 */
@Testcontainers
class OpenSearchVectorStoreFilterIT {

	@Container
	private static final OpenSearchContainer<?> opensearchContainer = new OpenSearchContainer<>(
			OpenSearchImage.DEFAULT_IMAGE);

	private OpenSearchClient client;

	private OpenSearchVectorStore vectorStore;

	@BeforeEach
	void setUp() throws URISyntaxException, IOException {
		this.client = new OpenSearchClient(
				ApacheHttpClient5TransportBuilder.builder(HttpHost.create(opensearchContainer.getHttpHostAddress()))
					.build());
		this.vectorStore = OpenSearchVectorStore.builder(this.client, new FixedDimensionEmbeddingModel(4))
			.initializeSchema(true)
			.build();
		this.vectorStore.afterPropertiesSet();
		this.vectorStore.add(Stream.of("New York", "New Orleans", "York", "OR", "CA")
			.map(city -> new Document(city, Map.of("city", city)))
			.toList());
		refresh();
	}

	@AfterEach
	void tearDown() throws IOException {
		this.client.indices().delete(delete -> delete.index(OpenSearchVectorStore.DEFAULT_INDEX_NAME));
		this.client._transport().close();
	}

	@ParameterizedTest
	@MethodSource("stringFilters")
	void searchMatchesOnlyTheFilteredString(String filter, List<String> expected) {
		assertThat(search(filter)).containsExactlyInAnyOrderElementsOf(expected);
	}

	static Stream<Arguments> stringFilters() {
		return Stream.of(Arguments.of("city == 'New York'", List.of("New York")),
				Arguments.of("city in ['New York', 'CA']", List.of("New York", "CA")),
				Arguments.of("city nin ['New York', 'CA']", List.of("New Orleans", "York", "OR")),
				Arguments.of("city == 'OR'", List.of("OR")), Arguments.of("city in ['CA', 'OR']", List.of("CA", "OR")));
	}

	@Test
	void deleteRemovesOnlyTheFilteredString() throws IOException {
		this.vectorStore.delete("city == 'New York'");
		refresh();

		assertThat(search(null)).containsExactlyInAnyOrder("New Orleans", "York", "OR", "CA");
	}

	@ParameterizedTest
	@ValueSource(strings = { "city == ''", "city == 'CA' && city == ''", "city in ['CA', '']" })
	void emptyStringIsRejectedInsteadOfWideningTheMatch(String filter) throws IOException {
		assertThatThrownBy(() -> search(filter)).isInstanceOf(OpenSearchException.class);
		assertThatThrownBy(() -> this.vectorStore.delete(filter)).isInstanceOf(IllegalStateException.class);
		refresh();

		assertThat(search(null)).containsExactlyInAnyOrder("New York", "New Orleans", "York", "OR", "CA");
	}

	private List<String> search(String filter) {
		SearchRequest.Builder request = SearchRequest.builder().query("ignored").topK(10).similarityThresholdAll();
		if (filter != null) {
			request.filterExpression(filter);
		}
		return this.vectorStore.similaritySearch(request.build()).stream().map(Document::getText).toList();
	}

	private void refresh() throws IOException {
		this.client.indices().refresh(refresh -> refresh.index(OpenSearchVectorStore.DEFAULT_INDEX_NAME));
	}

}
