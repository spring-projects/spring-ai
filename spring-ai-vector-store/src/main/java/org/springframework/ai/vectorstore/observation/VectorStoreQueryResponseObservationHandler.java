/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.observation;

import java.util.List;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationHandler;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import org.springframework.ai.document.Document;
import org.springframework.ai.observation.ObservabilityHelper;
import org.springframework.util.CollectionUtils;

/**
 * Handler for emitting the query response content to logs.
 *
 * @author Thomas Vitale
 * @author Jonatan Ivanov
 * @since 1.0.0
 */
public class VectorStoreQueryResponseObservationHandler implements ObservationHandler<VectorStoreObservationContext> {

	private static final Log logger = LogFactory.getLog(VectorStoreQueryResponseObservationHandler.class);

	@Override
	public void onStop(VectorStoreObservationContext context) {
		if (logger.isInfoEnabled()) {
			logger.info("Vector Store Query Response:\n" + ObservabilityHelper.concatenateStrings(documents(context)));
		}
	}

	private List<String> documents(VectorStoreObservationContext context) {
		if (CollectionUtils.isEmpty(context.getQueryResponse())) {
			return List.of();
		}

		return context.getQueryResponse().stream().map(Document::getText).toList();
	}

	@Override
	public boolean supportsContext(Observation.Context context) {
		return context instanceof VectorStoreObservationContext;
	}

}
