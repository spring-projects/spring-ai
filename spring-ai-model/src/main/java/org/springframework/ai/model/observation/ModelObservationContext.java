/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.observation;

import io.micrometer.observation.Observation;
import org.jspecify.annotations.Nullable;

import org.springframework.ai.observation.AiOperationMetadata;
import org.springframework.util.Assert;

/**
 * Context used when sending a request to a machine learning model and waiting for a
 * response from the model provider.
 *
 * @param <REQ> type of the request object
 * @param <RES> type of the response object
 * @author Thomas Vitale
 * @since 1.0.0
 */
public class ModelObservationContext<REQ, RES> extends Observation.Context {

	private final REQ request;

	private final AiOperationMetadata operationMetadata;

	private @Nullable RES response;

	public ModelObservationContext(REQ request, AiOperationMetadata operationMetadata) {
		Assert.notNull(request, "request cannot be null");
		Assert.notNull(operationMetadata, "operationMetadata cannot be null");
		this.request = request;
		this.operationMetadata = operationMetadata;
	}

	public REQ getRequest() {
		return this.request;
	}

	public AiOperationMetadata getOperationMetadata() {
		return this.operationMetadata;
	}

	public @Nullable RES getResponse() {
		return this.response;
	}

	public void setResponse(RES response) {
		Assert.notNull(response, "response cannot be null");
		this.response = response;
	}

}
