/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.rag.preretrieval.query.expansion;

import java.util.List;
import java.util.function.Function;

import org.springframework.ai.rag.Query;

/**
 * A component for expanding the input query into a list of queries, addressing challenges
 * such as poorly formed queries by providing alternative query formulations, or by
 * breaking down complex problems into simpler sub-queries.
 *
 * @author Thomas Vitale
 * @since 1.0.0
 */
public interface QueryExpander extends Function<Query, List<Query>> {

	/**
	 * Expands the given query into a list of queries.
	 * @param query The original query to be expanded
	 * @return A list of expanded queries
	 */
	List<Query> expand(Query query);

	default List<Query> apply(Query query) {
		return expand(query);
	}

}
