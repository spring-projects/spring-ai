/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.rag.preretrieval.query.transformation;

import java.util.function.Function;

import org.springframework.ai.rag.Query;

/**
 * A component for transforming the input query to make it more effective for retrieval
 * tasks, addressing challenges such as poorly formed queries, ambiguous terms, complex
 * vocabulary, or unsupported languages.
 *
 * @author Thomas Vitale
 * @since 1.0.0
 */
public interface QueryTransformer extends Function<Query, Query> {

	/**
	 * Transforms the given query according to the implemented strategy.
	 * @param query The original query to transform
	 * @return The transformed query
	 */
	Query transform(Query query);

	default Query apply(Query query) {
		return transform(query);
	}

}
