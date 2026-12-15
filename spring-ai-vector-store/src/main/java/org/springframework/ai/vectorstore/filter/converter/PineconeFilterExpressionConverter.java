/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.filter.converter;

import java.util.Locale;

import org.springframework.ai.vectorstore.filter.Filter.Expression;
import org.springframework.ai.vectorstore.filter.Filter.ExpressionType;
import org.springframework.ai.vectorstore.filter.Filter.Key;
import org.springframework.util.Assert;

/**
 * Converts {@link Expression} into Pinecone metadata filter expression format.
 * (<a href="https://docs.pinecone.io/docs/metadata-filtering">Metadata filtering</a>)
 *
 * @author Christian Tzolov
 */
public class PineconeFilterExpressionConverter extends AbstractFilterExpressionConverter {

	@Override
	protected void doExpression(Expression exp, StringBuilder context) {
		Assert.state(exp.right() != null, "Codepath expects exp.right to be non-null");
		context.append("{");
		if (exp.type() == ExpressionType.AND || exp.type() == ExpressionType.OR) {
			context.append(getOperationSymbol(exp));
			context.append("[");
			this.convertOperand(exp.left(), context);
			context.append(",");
			this.convertOperand(exp.right(), context);
			context.append("]");
		}
		else {
			this.convertOperand(exp.left(), context);
			context.append("{");
			context.append(getOperationSymbol(exp));
			this.convertOperand(exp.right(), context);
			context.append("}");
		}
		context.append("}");

	}

	private String getOperationSymbol(Expression exp) {
		return "\"$" + exp.type().toString().toLowerCase(Locale.ROOT) + "\": ";
	}

	@Override
	protected void doKey(Key key, StringBuilder context) {
		var identifier = key.key();
		// JSON-encode the key so characters such as " and \ cannot break out of the
		// property
		// name and inject operators (e.g. $or) into the serialized filter document.
		emitJsonValue(identifier, context);
		context.append(": ");
	}

	@Override
	protected void doSingleValue(Object value, StringBuilder context) {
		emitJsonValue(value, context);
	}

}
