/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.rag.retrieval.join;

import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import org.springframework.ai.document.Document;
import org.springframework.ai.rag.Query;
import org.springframework.util.Assert;

/**
 * Combines documents retrieved based on multiple queries and from multiple data sources
 * using Reciprocal Rank Fusion (RRF). Each unique document receives a fused score of
 * {@code sum(1.0 / (rankConstant + rank))} across every ranked result list in which it
 * appears, where {@code rank} is 1-based.
 *
 * <p>
 * In case of duplicate documents across lists, the first occurrence is kept and returned
 * as a new {@link Document} copy with its score set to the fused RRF score. If a document
 * appears more than once within the same ranked list, only its highest (first) rank
 * contributes to the score. The result is sorted by fused score in descending order.
 *
 * <p>
 * Example usage: <pre>{@code
 * DocumentJoiner documentJoiner = RrfDocumentJoiner.builder()
 *     .rankConstant(60)
 *     .build();
 * List<Document> documents = documentJoiner.join(documentsForQuery);
 * }</pre>
 *
 * @since 2.1.2
 */
public final class RrfDocumentJoiner implements DocumentJoiner {

	public static final int DEFAULT_RANK_CONSTANT = 60;

	private static final Log logger = LogFactory.getLog(RrfDocumentJoiner.class);

	private final int rankConstant;

	public RrfDocumentJoiner() {
		this(DEFAULT_RANK_CONSTANT);
	}

	public RrfDocumentJoiner(int rankConstant) {
		Assert.isTrue(rankConstant > 0, "rankConstant must be greater than 0");
		this.rankConstant = rankConstant;
	}

	@Override
	public List<Document> join(Map<Query, List<List<Document>>> documentsForQuery) {
		Assert.notNull(documentsForQuery, "documentsForQuery cannot be null");
		Assert.noNullElements(documentsForQuery.keySet(), "documentsForQuery cannot contain null keys");
		Assert.noNullElements(documentsForQuery.values(), "documentsForQuery cannot contain null values");

		logger.debug("Joining documents by reciprocal rank fusion");

		Map<String, Document> documentsById = new LinkedHashMap<>();
		Map<String, Double> scoresById = new LinkedHashMap<>();

		for (List<List<Document>> documentLists : documentsForQuery.values()) {
			for (List<Document> rankedList : documentLists) {
				Set<String> seenInList = new HashSet<>();
				int rank = 1;
				for (Document document : rankedList) {
					if (seenInList.add(document.getId())) {
						documentsById.putIfAbsent(document.getId(), document);
						double rrfContribution = 1.0 / (this.rankConstant + rank);
						scoresById.merge(document.getId(), rrfContribution, Double::sum);
						rank++;
					}
				}
			}
		}

		return documentsById.entrySet()
			.stream()
			.map(entry -> entry.getValue().mutate().score(scoresById.get(entry.getKey())).build())
			.sorted(Comparator.comparingDouble((Document doc) -> doc.getScore() != null ? doc.getScore() : 0.0)
				.reversed())
			.toList();
	}

	public static Builder builder() {
		return new Builder();
	}

	/**
	 * Builder for {@link RrfDocumentJoiner}.
	 */
	public static final class Builder {

		private int rankConstant = DEFAULT_RANK_CONSTANT;

		private Builder() {
		}

		/**
		 * Sets the RRF smoothing constant {@code k} used in
		 * {@code 1.0 / (rankConstant + rank)}. Defaults to
		 * {@value #DEFAULT_RANK_CONSTANT}.
		 * @param rankConstant a positive integer
		 * @return this builder
		 */
		public Builder rankConstant(int rankConstant) {
			this.rankConstant = rankConstant;
			return this;
		}

		/**
		 * Builds a new {@link RrfDocumentJoiner} instance.
		 * @return the configured joiner
		 */
		public RrfDocumentJoiner build() {
			return new RrfDocumentJoiner(this.rankConstant);
		}

	}

}
