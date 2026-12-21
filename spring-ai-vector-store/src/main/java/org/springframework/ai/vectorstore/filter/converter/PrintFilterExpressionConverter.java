/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.filter.converter;

import org.springframework.ai.vectorstore.filter.Filter.Expression;
import org.springframework.ai.vectorstore.filter.Filter.Group;
import org.springframework.ai.vectorstore.filter.Filter.Key;

/**
 * Converts {@link Expression} into test string format.
 *
 * @author Christian Tzolov
 */
public class PrintFilterExpressionConverter extends AbstractFilterExpressionConverter {

	public void doExpression(Expression expression, StringBuilder context) {
		this.convertOperand(expression.left(), context);
		context.append(" ").append(expression.type()).append(" ");
		if (expression.right() != null) {
			this.convertOperand(expression.right(), context);
		}
		else {
			context.append("null");
		}

	}

	public void doKey(Key key, StringBuilder context) {
		context.append(key.key());
	}

	@Override
	public void doStartGroup(Group group, StringBuilder context) {
		context.append("(");
	}

	@Override
	public void doEndGroup(Group group, StringBuilder context) {
		context.append(")");
	}

	@Override
	protected void doSingleValue(Object value, StringBuilder context) {
		emitJsonValue(value, context);
	}

}
