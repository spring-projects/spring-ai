/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.elasticsearch;

/**
 * https://www.elastic.co/guide/en/elasticsearch/reference/master/dense-vector.html
 * max_inner_product is currently not supported because the distance value is not
 * normalized and would not comply with the requirement of being between 0 and 1
 *
 * @author Laura Trotta
 * @since 1.0.0
 */
public enum SimilarityFunction {

	l2_norm, dot_product, cosine

}
