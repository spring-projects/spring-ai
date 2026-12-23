/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore;

import java.util.List;

import org.junit.jupiter.api.Test;

import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.filter.Filter;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests for the default {@link VectorStore#upsert(List)} implementation, which stores
 * that have not opted in inherit.
 *
 * @author Soby Chacko
 */
class VectorStoreUpsertDefaultTests {

	@Test
	void defaultUpsertThrowsWithStoreNameInMessage() {
		VectorStore store = new NoOpVectorStore();

		List<EmbeddedDocument> entries = List
			.of(new EmbeddedDocument(Document.builder().id("a").text("hello").build(), new float[] { 0.1f, 0.2f }));

		assertThatThrownBy(() -> store.upsert(entries)).isInstanceOf(UnsupportedOperationException.class)
			.hasMessageContaining("NoOpVectorStore")
			.hasMessageContaining("does not support upsert");
	}

	/**
	 * A minimal {@link VectorStore} that does not override {@code upsert}, used to
	 * exercise the interface default.
	 */
	private static final class NoOpVectorStore implements VectorStore {

		@Override
		public void add(List<Document> documents) {
		}

		@Override
		public void delete(List<String> idList) {
		}

		@Override
		public void delete(Filter.Expression filterExpression) {
		}

		@Override
		public List<Document> similaritySearch(SearchRequest request) {
			return List.of();
		}

	}

}
