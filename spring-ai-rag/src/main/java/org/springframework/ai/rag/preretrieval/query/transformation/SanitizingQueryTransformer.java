/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.rag.preretrieval.query.transformation;

import java.util.ArrayList;
import java.util.List;

import org.springframework.ai.chat.client.advisor.MessageMinimizer;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.minimization.DataMinimizationPolicy;
import org.springframework.ai.minimization.SensitiveDataPresentException;
import org.springframework.ai.rag.Query;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

/**
 * {@link QueryTransformer} that rewrites sensitive spans in the query text and in the
 * conversation history before later transformers or the retriever see them. History
 * messages are rewritten part by part, including tool-call arguments, tool results, and
 * unsigned reasoning. Register it first when a later transformer calls a model.
 * Fail-closed policies, and matches that cannot be rewritten, throw
 * {@link SensitiveDataPresentException}.
 *
 * @author Lordwill Kandiro
 * @since 2.1.2
 */
public final class SanitizingQueryTransformer implements QueryTransformer {

	private final DataMinimizationPolicy policy;

	private final MessageMinimizer minimizer;

	public SanitizingQueryTransformer(DataMinimizationPolicy policy) {
		Assert.notNull(policy, "policy must not be null");
		this.policy = policy;
		this.minimizer = new MessageMinimizer(policy);
	}

	@Override
	public Query transform(Query query) {
		Assert.notNull(query, "query must not be null");
		String sanitizedText = sanitizeQueryText(query.text());
		List<Message> history = sanitizeHistory(query.history());
		if (sanitizedText.equals(query.text()) && history.equals(query.history())) {
			return query;
		}
		return query.mutate().text(sanitizedText).history(history).build();
	}

	private String sanitizeQueryText(String text) {
		DataMinimizationPolicy.SanitizeResult result = this.policy.sanitizeJsonWithResult(text);
		if (result.blocked()) {
			throw new SensitiveDataPresentException(result.matches());
		}
		// Query requires non-blank text. REMOVE can delete the whole query.
		return StringUtils.hasText(result.text()) ? result.text() : "[REDACTED]";
	}

	private List<Message> sanitizeHistory(List<Message> history) {
		List<Message> sanitized = new ArrayList<>(history.size());
		boolean changed = false;
		for (Message message : history) {
			MessageMinimizer.Result result = this.minimizer.sanitize(message);
			if (result.blocked()) {
				throw new SensitiveDataPresentException(result.matches());
			}
			changed |= result.changed();
			sanitized.add(result.message());
		}
		return changed ? List.copyOf(sanitized) : history;
	}

}
