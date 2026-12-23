/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.couchbase;

/**
 * Choose whether the Vector store should prioritize recall or latency when returning
 * similar vectors in search results. See
 * https://docs.couchbase.com/server/current/search/child-field-options-reference.html for
 * more details.
 *
 * @author Laurent Doguin
 * @since 1.0.0
 */
public enum CouchbaseIndexOptimization {

	/**
	 * recall: The Search Service prioritizes returning the most accurate result. This may
	 * increase resource usage for Search queries.
	 */
	recall,
	/**
	 * latency: The Search Service prioritizes returning results with lower latency. This
	 * may reduce the accuracy of results.
	 */
	latency

}
