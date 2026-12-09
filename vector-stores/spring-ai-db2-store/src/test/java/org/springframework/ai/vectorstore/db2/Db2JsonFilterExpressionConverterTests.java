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

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.ai.vectorstore.filter.FilterExpressionTextParser;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link Db2JsonFilterExpressionConverter}. They do not need a database.
 *
 * @author Spring AI contributors
 */
class Db2JsonFilterExpressionConverterTests {

	private final Db2JsonFilterExpressionConverter converter = new Db2JsonFilterExpressionConverter();

	private final FilterExpressionBuilder b = new FilterExpressionBuilder();

	private static final String NUMERIC_PREFIX = "CASE WHEN REGEXP_LIKE(RTRIM(CAST(SUBSTR(JSON_VALUE(metadata, '$.%1$s'), 1, 64) AS VARCHAR(64))), "
			+ "'^-?[0-9]+([.][0-9]+)?([eE][+-]?[0-9]+)?$') THEN CAST(RTRIM(CAST(SUBSTR(JSON_VALUE(metadata, '$.%1$s'), 1, 64) AS VARCHAR(64))) AS DOUBLE) END ";

	@Test
	void stringEquality() {
		var result = this.converter.convert(this.b.eq("country", "BG").build());
		assertThat(result.sql()).isEqualTo("JSON_VALUE(metadata, '$.country') = ?");
		assertThat(result.parameters()).containsExactly("BG");
	}

	@Test
	void notEqual() {
		var result = this.converter.convert(this.b.ne("country", "BG").build());
		assertThat(result.sql()).isEqualTo("JSON_VALUE(metadata, '$.country') <> ?");
		assertThat(result.parameters()).containsExactly("BG");
	}

	@Test
	void booleanComparesAsText() {
		var result = this.converter.convert(this.b.eq("active", true).build());
		assertThat(result.sql()).isEqualTo("JSON_VALUE(metadata, '$.active') = ?");
		assertThat(result.parameters()).containsExactly("true");
	}

	@Test
	void numbersUseGuardedCastAndAreBoundAsDouble() {
		var result = this.converter.convert(this.b.gt("year", 2020).build());
		assertThat(result.sql()).isEqualTo(NUMERIC_PREFIX.formatted("year") + "> ?");
		assertThat(result.parameters()).containsExactly(2020.0);
	}

	@ParameterizedTest
	@ValueSource(strings = { ">=", "<", "<=" })
	void numericOperators(String op) {
		Filter.ExpressionType type = switch (op) {
			case ">=" -> Filter.ExpressionType.GTE;
			case "<" -> Filter.ExpressionType.LT;
			default -> Filter.ExpressionType.LTE;
		};
		var result = this.converter.convert(new Filter.Expression(type, new Filter.Key("n"), new Filter.Value(1.5)));
		assertThat(result.sql()).endsWith(" " + op + " ?");
		assertThat(result.parameters()).containsExactly(1.5);
	}

	@Test
	void andOrAreParenthesisedAndKeepParameterOrder() {
		var result = this.converter
			.convert(this.b.and(this.b.eq("a", "x"), this.b.or(this.b.eq("b", "y"), this.b.eq("c", "z"))).build());
		assertThat(result.sql()).isEqualTo(
				"(JSON_VALUE(metadata, '$.a') = ? AND (JSON_VALUE(metadata, '$.b') = ? OR JSON_VALUE(metadata, '$.c') = ?))");
		assertThat(result.parameters()).containsExactly("x", "y", "z");
	}

	@Test
	void inExpandsToOrOfEqualities() {
		var result = this.converter.convert(this.b.in("country", "BG", "NL").build());
		assertThat(result.sql())
			.isEqualTo("(JSON_VALUE(metadata, '$.country') = ? OR JSON_VALUE(metadata, '$.country') = ?)");
		assertThat(result.parameters()).containsExactly("BG", "NL");
	}

	@Test
	void notInExpandsToAndOfInequalities() {
		var result = this.converter.convert(this.b.nin("country", "BG", "NL").build());
		assertThat(result.sql())
			.isEqualTo("(JSON_VALUE(metadata, '$.country') <> ? AND JSON_VALUE(metadata, '$.country') <> ?)");
		assertThat(result.parameters()).containsExactly("BG", "NL");
	}

	@Test
	void numericInList() {
		var result = this.converter.convert(this.b.in("year", 2020, 2021).build());
		assertThat(result.sql())
			.isEqualTo("(" + NUMERIC_PREFIX.formatted("year") + "= ? OR " + NUMERIC_PREFIX.formatted("year") + "= ?)");
		assertThat(result.parameters()).containsExactly(2020.0, 2021.0);
	}

	@Test
	void emptyInListIsNeverTrueAndEmptyNinIsAlwaysTrue() {
		assertThat(this.converter
			.convert(new Filter.Expression(Filter.ExpressionType.IN, new Filter.Key("k"), new Filter.Value(List.of())))
			.sql()).isEqualTo("1 = 0");
		assertThat(this.converter
			.convert(new Filter.Expression(Filter.ExpressionType.NIN, new Filter.Key("k"), new Filter.Value(List.of())))
			.sql()).isEqualTo("1 = 1");
	}

	@Test
	void notIsNegatedBeforeConversion() {
		var result = this.converter.convert(this.b.not(this.b.eq("a", "x")).build());
		assertThat(result.sql()).isEqualTo("JSON_VALUE(metadata, '$.a') <> ?");
	}

	@Test
	void isNullAndIsNotNull() {
		assertThat(this.converter.convert(this.b.isNull("a").build()).sql())
			.isEqualTo("JSON_QUERY(metadata, '$.a') IS NULL");
		assertThat(this.converter.convert(this.b.isNotNull("a").build()).sql())
			.isEqualTo("JSON_QUERY(metadata, '$.a') IS NOT NULL");
		assertThat(this.converter.convert(this.b.isNull("a").build()).parameters()).isEmpty();
	}

	@Test
	void nestedKeys() {
		var result = this.converter.convert(this.b.eq("address.city", "Sofia").build());
		assertThat(result.sql()).isEqualTo("JSON_VALUE(metadata, '$.address.city') = ?");
	}

	@Test
	void groupsAreParenthesised() {
		Filter.Expression parsed = new FilterExpressionTextParser().parse("(a == 'x' || b == 'y') && c == 'z'");
		var result = this.converter.convert(parsed);
		assertThat(result.sql()).contains("((JSON_VALUE(metadata, '$.a') = ? OR JSON_VALUE(metadata, '$.b') = ?))");
		assertThat(result.parameters()).containsExactly("x", "y", "z");
	}

	@Test
	void valuesAreNeverInlined() {
		String hostile = "x' OR '1'='1'); DROP TABLE vector_store; --";
		var result = this.converter.convert(this.b.eq("a", hostile).build());
		assertThat(result.sql()).doesNotContain("DROP").doesNotContain("1'='1");
		assertThat(result.sql()).isEqualTo("JSON_VALUE(metadata, '$.a') = ?");
		assertThat(result.parameters()).containsExactly(hostile);
	}

	@ParameterizedTest
	@ValueSource(strings = { "a'b", "a\"b", "a);--", "a b'", "$", "a..b", ".a", "a.", "", "a[0]", "a*", "a?(@.x>1)",
			"a;b", "a\\b", "a/b", " a", "a ", "a\nb", "a--b'" })
	void hostileOrUnsupportedKeysAreRejected(String key) {
		assertThatIllegalArgumentException().isThrownBy(() -> this.converter
			.convert(new Filter.Expression(Filter.ExpressionType.EQ, new Filter.Key(key), new Filter.Value("v"))));
	}

	@ParameterizedTest
	@ValueSource(strings = { "country", "UPPER", "under_score", "x-y", "1st", "select", "a b", "ünï", "a.b.c" })
	void safeKeysAreAccepted(String key) {
		assertThat(Db2JsonFilterExpressionConverter.toJsonPath(key)).startsWith("$.");
	}

	@Test
	void overlongKeyIsRejected() {
		assertThatIllegalArgumentException()
			.isThrownBy(() -> Db2JsonFilterExpressionConverter.toJsonPath("a".repeat(257)));
	}

	@Test
	void listValueWithScalarOperatorIsRejected() {
		assertThatIllegalArgumentException()
			.isThrownBy(() -> this.converter.convert(new Filter.Expression(Filter.ExpressionType.EQ,
					new Filter.Key("a"), new Filter.Value(List.of("x", "y")))));
	}

	@Test
	void unsupportedValueTypeIsRejected() {
		assertThatIllegalArgumentException().isThrownBy(() -> this.converter.convert(
				new Filter.Expression(Filter.ExpressionType.EQ, new Filter.Key("a"), new Filter.Value(new Object()))));
	}

	@Test
	void customMetadataColumnIsUsedAndValidated() {
		var custom = new Db2JsonFilterExpressionConverter("meta_col");
		assertThat(custom.convert(this.b.eq("a", "x").build()).sql()).isEqualTo("JSON_VALUE(meta_col, '$.a') = ?");
		assertThatThrownBy(() -> new Db2JsonFilterExpressionConverter("meta; DROP"))
			.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> new Db2JsonFilterExpressionConverter(" "))
			.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void convertersAreReentrantAcrossCalls() {
		var first = this.converter.convert(this.b.eq("a", "1").build());
		var second = this.converter.convert(this.b.eq("b", "2").build());
		assertThat(first.parameters()).containsExactly("1");
		assertThat(second.parameters()).containsExactly("2");
	}

	@Test
	void convertExpressionReturnsSqlOnly() {
		assertThat(this.converter.convertExpression(this.b.eq("a", "x").build()))
			.isEqualTo("JSON_VALUE(metadata, '$.a') = ?");
	}

}
