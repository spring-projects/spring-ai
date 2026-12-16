/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.rag;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.AssertionsForClassTypes.assertThat;

/**
 * Unit tests for {@link Query}.
 *
 * @author Thomas Vitale
 */
class QueryTests {

	@Test
	void whenTextIsNullThenThrow() {
		assertThatThrownBy(() -> new Query(null)).isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("text cannot be null or empty");
	}

	@Test
	void whenTextIsEmptyThenThrow() {
		assertThatThrownBy(() -> new Query("")).isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("text cannot be null or empty");
	}

	@Test
	void whenTextIsBlankThenThrow() {
		assertThatThrownBy(() -> new Query("   ")).isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("text cannot be null or empty");
	}

	@Test
	void whenTextIsTabsAndSpacesThenThrow() {
		assertThatThrownBy(() -> new Query("\t\n  \r")).isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("text cannot be null or empty");
	}

	@Test
	void whenMultipleQueriesWithSameTextThenEqual() {
		String text = "Same query text";
		Query query1 = new Query(text);
		Query query2 = new Query(text);

		assertThat(query1).isEqualTo(query2);
		assertThat(query1.hashCode()).isEqualTo(query2.hashCode());
	}

	@Test
	void whenQueriesWithDifferentTextThenNotEqual() {
		Query query1 = new Query("First query");
		Query query2 = new Query("Second query");

		assertThat(query1).isNotEqualTo(query2);
		assertThat(query1.hashCode()).isNotEqualTo(query2.hashCode());
	}

	@Test
	void whenCompareQueryToNullThenNotEqual() {
		Query query = new Query("Test query");

		assertThat(query).isNotEqualTo(null);
	}

	@Test
	void whenCompareQueryToDifferentTypeThenNotEqual() {
		Query query = new Query("Test query");
		String notAQuery = "Test query";

		assertThat(query).isNotEqualTo(notAQuery);
	}

	@Test
	void toStringReturnsExpectedFormat() {
		Query query = new Query("Test query text");
		String toString = query.toString();

		assertThat(toString).contains("Query");
		assertThat(toString).contains("text");
		assertThat(toString).contains("Test query text");
	}

}
