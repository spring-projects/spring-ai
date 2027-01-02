/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.rag.postretrieval.document;

import java.util.ArrayList;
import java.util.List;

import org.springframework.ai.document.Document;
import org.springframework.ai.minimization.DataMinimizationPolicy;
import org.springframework.ai.minimization.SensitiveDataPresentException;
import org.springframework.ai.rag.Query;
import org.springframework.util.Assert;

/**
 * {@link DocumentPostProcessor} that redacts retrieved text with a
 * {@link DataMinimizationPolicy} before the documents are added to the prompt. Media
 * documents are left unchanged. A fail-closed policy, and a match that cannot be
 * rewritten in place, throw {@link SensitiveDataPresentException}.
 *
 * @author Lordwill Kandiro
 * @since 2.1.2
 */
public final class SanitizingDocumentPostProcessor implements DocumentPostProcessor {

	private final DataMinimizationPolicy policy;

	public SanitizingDocumentPostProcessor(DataMinimizationPolicy policy) {
		Assert.notNull(policy, "policy must not be null");
		this.policy = policy;
	}

	@Override
	public List<Document> process(Query query, List<Document> documents) {
		Assert.notNull(documents, "documents must not be null");
		List<Document> sanitized = new ArrayList<>(documents.size());
		for (Document document : documents) {
			sanitized.add(sanitize(document));
		}
		return List.copyOf(sanitized);
	}

	private Document sanitize(Document document) {
		if (!document.isText()) {
			return document;
		}
		String original = document.getText();
		if (original == null) {
			return document;
		}
		DataMinimizationPolicy.SanitizeResult result = this.policy.sanitizeJsonWithResult(original);
		if (result.blocked()) {
			throw new SensitiveDataPresentException(result.matches());
		}
		if (result.text().equals(original)) {
			return document;
		}
		return document.mutate().text(result.text()).build();
	}

}
