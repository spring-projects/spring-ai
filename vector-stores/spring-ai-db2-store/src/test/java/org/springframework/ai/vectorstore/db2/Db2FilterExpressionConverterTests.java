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

package org.springframework.ai.vectorstore.db2;

import org.junit.jupiter.api.Test;

import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;

import static org.assertj.core.api.Assertions.assertThat;

class Db2FilterExpressionConverterTests {

	private final Db2FilterExpressionConverter converter = new Db2FilterExpressionConverter();

	@Test
	void comparesNumbersUsingNumericJsonValues() {
		var builder = new FilterExpressionBuilder();

		assertThat(this.converter.convertExpression(builder.gte("year", 2020).build())).isEqualTo(
				"JSON_VALUE(metadata, 'strict $.\"year\"' RETURNING DECFLOAT(34) NULL ON EMPTY NULL ON ERROR) >= 2020");
	}

	@Test
	void escapesSqlLiteralsAndQuotesMetadataKeys() {
		var builder = new FilterExpressionBuilder();

		assertThat(this.converter.convertExpression(builder.eq("author's.name", "O'Brien").build()))
			.isEqualTo("JSON_VALUE(metadata, 'strict $.\"author''s.name\"' RETURNING VARCHAR(32672)"
					+ " NULL ON EMPTY NULL ON ERROR) = 'O''Brien'");
	}

	@Test
	void preservesNestedBooleanExpressions() {
		var builder = new FilterExpressionBuilder();
		var expression = builder
			.and(builder.or(builder.eq("category", "news"), builder.eq("category", "guide")),
					builder.in("year", 2025, 2026))
			.build();

		assertThat(this.converter.convertExpression(expression)).startsWith("((")
			.contains(" = 'news' OR ", " = 'guide') AND ", " IN (2025,2026)");
	}

}
