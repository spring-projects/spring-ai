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

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.vectorstore.filter.Filter.Expression;
import org.springframework.ai.vectorstore.filter.Filter.ExpressionType;
import org.springframework.ai.vectorstore.filter.Filter.Group;
import org.springframework.ai.vectorstore.filter.Filter.Key;
import org.springframework.ai.vectorstore.filter.Filter.Value;
import org.springframework.ai.vectorstore.filter.converter.AbstractFilterExpressionConverter;
import org.springframework.util.Assert;

final class Db2FilterExpressionConverter extends AbstractFilterExpressionConverter {

	@Override
	protected void doExpression(Expression expression, StringBuilder context) {
		if (expression.type() == ExpressionType.AND || expression.type() == ExpressionType.OR) {
			context.append('(');
			convertOperand(expression.left(), context);
			context.append(expression.type() == ExpressionType.AND ? " AND " : " OR ");
			convertOperand(Objects.requireNonNull(expression.right()), context);
			context.append(')');
			return;
		}
		Assert.isInstanceOf(Key.class, expression.left(), "Expected a metadata key");
		Key key = (Key) expression.left();
		if (expression.type() == ExpressionType.ISNULL || expression.type() == ExpressionType.ISNOTNULL) {
			doKey(key, context);
			context.append(expression.type() == ExpressionType.ISNULL ? " IS NULL" : " IS NOT NULL");
			return;
		}
		if (!(expression.right() instanceof Value value)) {
			throw new IllegalArgumentException("Expected a metadata value");
		}
		var operand = value.value();
		boolean membership = expression.type() == ExpressionType.IN || expression.type() == ExpressionType.NIN;
		boolean numeric;
		if (membership) {
			Assert.isInstanceOf(List.class, operand, "Expected a list of metadata values");
			List<?> values = (List<?>) operand;
			if (values.isEmpty()) {
				context.append(expression.type() == ExpressionType.IN ? "1 = 0" : "1 = 1");
				return;
			}
			numeric = values.get(0) instanceof Number;
			Assert.isTrue(values.stream().allMatch(item -> (item instanceof Number) == numeric),
					"All metadata values must use the same comparison type");
		}
		else {
			Assert.isTrue(!(operand instanceof List<?>), "Expected a scalar metadata value");
			numeric = operand instanceof Number;
		}
		appendKey(key, numeric, context);
		String operator = switch (expression.type()) {
			case EQ -> " = ";
			case NE -> " <> ";
			case LT -> " < ";
			case LTE -> " <= ";
			case GT -> " > ";
			case GTE -> " >= ";
			case IN -> " IN ";
			case NIN -> " NOT IN ";
			default -> throw new IllegalArgumentException("Unsupported filter operator: " + expression.type());
		};
		context.append(operator);
		doValue(value, context);
	}

	@Override
	protected void doKey(Key key, StringBuilder context) {
		appendKey(key, false, context);
	}

	private void appendKey(Key key, boolean numeric, StringBuilder context) {
		String path = key.key().replace(".", "\\.").replace("*", "\\*").replace("[", "\\[").replace("]", "\\]");
		context.append("JSON_VALUE(metadata, ");
		appendString("strict $." + path, context);
		context.append(numeric ? " RETURNING DECFLOAT(34)" : " RETURNING VARCHAR(32672)");
		context.append(" NULL ON EMPTY NULL ON ERROR)");
	}

	@Override
	protected void doSingleValue(@Nullable Object value, StringBuilder context) {
		if (value instanceof Number number) {
			context.append(new BigDecimal(number.toString()).toString());
		}
		else if (value instanceof Date date) {
			appendString(ISO_DATE_FORMATTER.format(date.toInstant()), context);
		}
		else if (value instanceof String || value instanceof Boolean) {
			appendString(value.toString(), context);
		}
		else {
			throw new IllegalArgumentException("Unsupported metadata filter value: " + value);
		}
	}

	private void appendString(String value, StringBuilder context) {
		context.append('\'').append(value.replace("'", "''")).append('\'');
	}

	@Override
	protected void doStartValueRange(Value value, StringBuilder context) {
		context.append('(');
	}

	@Override
	protected void doEndValueRange(Value value, StringBuilder context) {
		context.append(')');
	}

	@Override
	protected void doStartGroup(Group group, StringBuilder context) {
		context.append('(');
	}

	@Override
	protected void doEndGroup(Group group, StringBuilder context) {
		context.append(')');
	}

}
