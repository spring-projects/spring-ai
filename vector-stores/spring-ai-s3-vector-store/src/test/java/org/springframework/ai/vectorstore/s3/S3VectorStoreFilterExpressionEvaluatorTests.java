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

package org.springframework.ai.vectorstore.s3;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@link S3VectorStoreFilterExpressionEvaluator}.
 *
 * @author Musab Zafar
 */
class S3VectorStoreFilterExpressionEvaluatorTests {

	private static final long ABOVE_DOUBLE_PRECISION = 9_007_199_254_740_993L;

	private static final Map<String, Object> METADATA = Map.of("id", new BigDecimal(ABOVE_DOUBLE_PRECISION - 1));

	private final S3VectorStoreFilterExpressionEvaluator evaluator = new S3VectorStoreFilterExpressionEvaluator();

	private final FilterExpressionBuilder b = new FilterExpressionBuilder();

	@Test
	void eqDistinguishesLongsBeyondDoublePrecision() {
		assertThat(this.evaluator.evaluate(this.b.eq("id", ABOVE_DOUBLE_PRECISION).build(), METADATA)).isFalse();
		assertThat(this.evaluator.evaluate(this.b.eq("id", ABOVE_DOUBLE_PRECISION - 1).build(), METADATA)).isTrue();
	}

	@Test
	void neDistinguishesLongsBeyondDoublePrecision() {
		assertThat(this.evaluator.evaluate(this.b.ne("id", ABOVE_DOUBLE_PRECISION).build(), METADATA)).isTrue();
	}

	@Test
	void rangeComparesLongsBeyondDoublePrecision() {
		assertThat(this.evaluator.evaluate(this.b.lt("id", ABOVE_DOUBLE_PRECISION).build(), METADATA)).isTrue();
		assertThat(this.evaluator.evaluate(this.b.gte("id", ABOVE_DOUBLE_PRECISION).build(), METADATA)).isFalse();
	}

	@Test
	void inDistinguishesLongsBeyondDoublePrecision() {
		assertThat(this.evaluator.evaluate(this.b.in("id", List.of(ABOVE_DOUBLE_PRECISION)).build(), METADATA))
			.isFalse();
		assertThat(this.evaluator.evaluate(this.b.nin("id", List.of(ABOVE_DOUBLE_PRECISION)).build(), METADATA))
			.isTrue();
	}

	@Test
	void doubleFilterValueMatchesTheDecimalItPrintsAs() {
		Map<String, Object> metadata = Map.of("price", new BigDecimal("0.1"));
		assertThat(this.evaluator.evaluate(this.b.eq("price", 0.1).build(), metadata)).isTrue();
		assertThat(this.evaluator.evaluate(this.b.eq("price", 0.1f).build(), metadata)).isTrue();
	}

	@Test
	void numbersWithDifferentScalesAreEqual() {
		Map<String, Object> metadata = Map.of("page", new BigDecimal("2.00"));
		assertThat(this.evaluator.evaluate(this.b.eq("page", 2).build(), metadata)).isTrue();
		assertThat(this.evaluator.evaluate(this.b.gt("page", 1.5).build(), metadata)).isTrue();
	}

	@Test
	void nonFiniteFilterValuesStillCompare() {
		Map<String, Object> metadata = Map.of("score", new BigDecimal("1E+308"));
		assertThat(this.evaluator.evaluate(this.b.lt("score", Double.POSITIVE_INFINITY).build(), metadata)).isTrue();
		assertThat(this.evaluator.evaluate(this.b.gt("score", Double.NEGATIVE_INFINITY).build(), metadata)).isTrue();
	}

}
