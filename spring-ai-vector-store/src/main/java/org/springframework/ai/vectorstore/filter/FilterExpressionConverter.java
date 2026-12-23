/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.filter;

/**
 * Converters a generic, portable {@link Filter.Expression} into a
 * {@link org.springframework.ai.vectorstore.VectorStore} specific expression language
 * format.
 *
 * @author Christian Tzolov
 */
public interface FilterExpressionConverter {

	/**
	 * Convert the given {@link Filter.Expression} into a {@link String} representation.
	 * @param expression the expression to convert
	 * @return the converted expression
	 */
	String convertExpression(Filter.Expression expression);

}
