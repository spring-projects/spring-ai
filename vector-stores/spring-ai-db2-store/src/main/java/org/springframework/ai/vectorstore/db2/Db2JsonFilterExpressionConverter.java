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

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.regex.Pattern;

import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.filter.converter.AbstractFilterExpressionConverter;
import org.springframework.util.Assert;

/**
 * Converts a {@link Filter.Expression} into an IBM Db2 SQL predicate over a JSON metadata
 * column, using {@code JSON_VALUE} and {@code JSON_QUERY}.
 * <p>
 * Db2 does not accept bind parameters for SQL/JSON path expressions, so metadata keys are
 * validated against a strict allow-list and inlined into the path, while every
 * <em>value</em> is emitted as a {@code ?} placeholder and returned separately by
 * {@link #convert(Filter.Expression)}. A key that contains characters outside the
 * allow-list is rejected with an {@link IllegalArgumentException} instead of being
 * escaped.
 * <p>
 * Semantics, verified on Db2 12.1.6:
 * <ul>
 * <li>String and boolean comparisons are done on the {@code JSON_VALUE} text; booleans
 * compare as {@code 'true'} / {@code 'false'}.</li>
 * <li>Number comparisons use a regex-guarded {@code DOUBLE} cast, so documents whose
 * value is not numeric (or is missing) simply do not match instead of failing the whole
 * query.</li>
 * <li>As in SQL, a missing key never matches {@code ==}, {@code !=}, {@code IN} or
 * {@code NIN}; use {@code ISNULL} to select documents without a key.</li>
 * <li>{@code ISNULL} matches a missing key or a JSON {@code null}; {@code ISNOTNULL}
 * matches any present non-null value.</li>
 * <li>Nested fields are addressed with dots, for example {@code address.city}.</li>
 * </ul>
 *
 * @author Spring AI contributors
 * @since 2.1.1
 */
public class Db2JsonFilterExpressionConverter extends AbstractFilterExpressionConverter {

	private static final String DEFAULT_METADATA_COLUMN = "metadata";

	private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z_][A-Za-z0-9_]{0,127}");

	// One member name of a SQL/JSON path. Db2 rejects quoted member names (they return
	// NULL), so names are inlined unquoted and must therefore be conservative.
	private static final Pattern PATH_SEGMENT = Pattern
		.compile("[\\p{L}\\p{N}_](?:[\\p{L}\\p{N}_\\- ]*[\\p{L}\\p{N}_])?");

	private static final int MAX_KEY_LENGTH = 256;

	private static final ThreadLocal<List<Object>> PARAMETERS = new ThreadLocal<>();

	private final String metadataColumn;

	/**
	 * Create a converter for a column named {@code metadata}.
	 */
	public Db2JsonFilterExpressionConverter() {
		this(DEFAULT_METADATA_COLUMN);
	}

	/**
	 * Create a converter for the given JSON column.
	 * @param metadataColumn unquoted SQL identifier of the column holding the JSON
	 * metadata
	 */
	public Db2JsonFilterExpressionConverter(String metadataColumn) {
		Assert.hasText(metadataColumn, "Metadata column name must not be empty");
		Assert.isTrue(IDENTIFIER.matcher(metadataColumn).matches(),
				"Metadata column name must be an unquoted SQL identifier: " + metadataColumn);
		this.metadataColumn = metadataColumn;
	}

	/**
	 * Convert the expression into a SQL predicate and its ordered bind values.
	 * @param expression the filter expression
	 * @return the predicate containing {@code ?} placeholders and the values to bind, in
	 * placeholder order
	 */
	public Result convert(Filter.Expression expression) {
		List<Object> previous = PARAMETERS.get();
		List<Object> parameters = new ArrayList<>();
		PARAMETERS.set(parameters);
		try {
			String sql = super.convertExpression(expression);
			return new Result(sql, List.copyOf(parameters));
		}
		finally {
			if (previous == null) {
				PARAMETERS.remove();
			}
			else {
				PARAMETERS.set(previous);
			}
		}
	}

	/**
	 * Returns only the SQL text, which contains {@code ?} placeholders. Use
	 * {@link #convert(Filter.Expression)} to obtain the values that must be bound.
	 */
	@Override
	public String convertExpression(Filter.Expression expression) {
		return convert(expression).sql();
	}

	@Override
	protected void doExpression(Filter.Expression expression, StringBuilder context) {
		switch (expression.type()) {
			case AND, OR -> {
				context.append('(');
				convertOperand(expression.left(), context);
				context.append(expression.type() == Filter.ExpressionType.AND ? " AND " : " OR ");
				convertOperand(requireRight(expression), context);
				context.append(')');
			}
			case EQ -> comparison(expression, "=", context);
			case NE -> comparison(expression, "<>", context);
			case GT -> comparison(expression, ">", context);
			case GTE -> comparison(expression, ">=", context);
			case LT -> comparison(expression, "<", context);
			case LTE -> comparison(expression, "<=", context);
			case IN -> inList(expression, false, context);
			case NIN -> inList(expression, true, context);
			case ISNULL -> context.append("JSON_QUERY(")
				.append(this.metadataColumn)
				.append(", ")
				.append(path(expression.left()))
				.append(") IS NULL");
			case ISNOTNULL -> context.append("JSON_QUERY(")
				.append(this.metadataColumn)
				.append(", ")
				.append(path(expression.left()))
				.append(") IS NOT NULL");
			default -> throw new UnsupportedOperationException("Not supported expression type: " + expression.type());
		}
	}

	private void comparison(Filter.Expression expression, String operator, StringBuilder context) {
		Object value = singleValue(requireRight(expression));
		appendComparison(path(expression.left()), operator, value, context);
	}

	private void inList(Filter.Expression expression, boolean negate, StringBuilder context) {
		Object raw = ((Filter.Value) requireRight(expression)).value();
		if (!(raw instanceof List<?> values)) {
			throw new IllegalArgumentException(
					"IN/NIN requires a list of values but got: " + (raw == null ? "null" : raw.getClass().getName()));
		}
		if (values.isEmpty()) {
			context.append(negate ? "1 = 1" : "1 = 0");
			return;
		}
		String path = path(expression.left());
		context.append('(');
		for (int i = 0; i < values.size(); i++) {
			if (i > 0) {
				context.append(negate ? " AND " : " OR ");
			}
			appendComparison(path, negate ? "<>" : "=", normalizeDateString(values.get(i)), context);
		}
		context.append(')');
	}

	private void appendComparison(String path, String operator, Object value, StringBuilder context) {
		if (value instanceof Number number) {
			String text = "RTRIM(CAST(SUBSTR(JSON_VALUE(" + this.metadataColumn + ", " + path
					+ "), 1, 64) AS VARCHAR(64)))";
			context.append("CASE WHEN REGEXP_LIKE(")
				.append(text)
				.append(", '^-?[0-9]+([.][0-9]+)?([eE][+-]?[0-9]+)?$') THEN CAST(")
				.append(text)
				.append(" AS DOUBLE) END ")
				.append(operator)
				.append(" ?");
			addParameter(number.doubleValue());
			return;
		}
		context.append("JSON_VALUE(").append(this.metadataColumn).append(", ").append(path).append(") ");
		context.append(operator).append(" ?");
		addParameter(textOf(value));
	}

	private static String textOf(Object value) {
		if (value instanceof Date date) {
			return ISO_DATE_FORMATTER.format(date.toInstant());
		}
		if (value instanceof String || value instanceof Boolean) {
			return value.toString();
		}
		throw new IllegalArgumentException("Unsupported filter value type: " + value.getClass().getName());
	}

	private static Object singleValue(Filter.Operand operand) {
		Object value = ((Filter.Value) operand).value();
		if (value instanceof List) {
			throw new IllegalArgumentException("A list value is only supported with IN and NIN");
		}
		return normalizeDateString(value);
	}

	private static Filter.Operand requireRight(Filter.Expression expression) {
		Filter.Operand right = expression.right();
		Assert.state(right != null, "expression should have a right operand");
		return right;
	}

	private static String path(Filter.Operand operand) {
		if (!(operand instanceof Filter.Key key)) {
			throw new IllegalArgumentException("The left operand of a comparison must be a key");
		}
		return "'" + toJsonPath(key.key()) + "'";
	}

	/**
	 * Validate a filter key and turn it into an SQL/JSON path such as {@code $.a.b}.
	 * @param key the metadata key; dots separate nested members
	 * @return the path, safe to place inside a single-quoted SQL literal
	 * @throws IllegalArgumentException if a member name contains characters other than
	 * letters, digits, underscore, hyphen and inner spaces
	 */
	static String toJsonPath(String key) {
		Assert.hasText(key, "Filter key must not be empty");
		if (key.length() > MAX_KEY_LENGTH) {
			throw new IllegalArgumentException("Filter key is longer than " + MAX_KEY_LENGTH + " characters");
		}
		StringBuilder path = new StringBuilder("$");
		for (String segment : key.split("\\.", -1)) {
			if (!PATH_SEGMENT.matcher(segment).matches()) {
				throw new IllegalArgumentException("Unsupported metadata filter key '" + key
						+ "': each member name must consist of letters, digits, '_', '-' or inner spaces");
			}
			path.append('.').append(segment);
		}
		return path.toString();
	}

	private static void addParameter(Object value) {
		List<Object> parameters = PARAMETERS.get();
		Assert.state(parameters != null, "Filter parameters are only available during convert()");
		parameters.add(value);
	}

	@Override
	protected void doKey(Filter.Key filterKey, StringBuilder context) {
		throw new IllegalStateException("Keys are emitted by the comparison handlers");
	}

	@Override
	protected void doSingleValue(Object value, StringBuilder context) {
		throw new IllegalStateException("Values are bound by the comparison handlers");
	}

	@Override
	protected void doStartGroup(Filter.Group group, StringBuilder context) {
		context.append('(');
	}

	@Override
	protected void doEndGroup(Filter.Group group, StringBuilder context) {
		context.append(')');
	}

	/**
	 * A converted filter: a SQL predicate with {@code ?} placeholders and the values to
	 * bind to them.
	 *
	 * @param sql the predicate
	 * @param parameters the bind values, in placeholder order
	 */
	public record Result(String sql, List<Object> parameters) {

	}

}
