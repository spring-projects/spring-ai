/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.s3;

import software.amazon.awssdk.core.document.Document;

import org.springframework.ai.vectorstore.filter.Filter;

/**
 * FilterExpression DLS converter specific for AWS S3 Vector Store since SDK required AWS
 * Document object.
 *
 * @author Matej Nedic
 */
public interface S3VectorFilterExpressionConverter {

	/**
	 * Convert the given {@link Filter.Expression} into a {@link Document} representation.
	 * @param expression the expression to convert
	 * @return the converted expression
	 */
	Document convertExpression(Filter.Expression expression);

}
