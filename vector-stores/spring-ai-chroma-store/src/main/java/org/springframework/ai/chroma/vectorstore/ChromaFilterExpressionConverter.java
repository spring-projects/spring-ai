/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chroma.vectorstore;

import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.filter.converter.PineconeFilterExpressionConverter;

/**
 * Converts {@link Filter.Expression} into Chroma metadata filter expression format.
 * (https://docs.trychroma.com/usage-guide#using-where-filters)
 *
 * @author Christian Tzolov
 */
public class ChromaFilterExpressionConverter extends PineconeFilterExpressionConverter {

}
