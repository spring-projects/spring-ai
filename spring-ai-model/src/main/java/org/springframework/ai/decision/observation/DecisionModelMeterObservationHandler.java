/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.decision.observation;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationHandler;

import org.springframework.ai.decision.DecisionResponse;
import org.springframework.ai.model.observation.ModelUsageMetricsGenerator;

/**
 * Handler for generating token usage metrics from decision model observations. Usage is
 * recorded once per request, however many questions it carries.
 *
 * @author Thomas Vitale
 * @since 2.1.0
 */
public class DecisionModelMeterObservationHandler implements ObservationHandler<DecisionModelObservationContext> {

	private final MeterRegistry meterRegistry;

	public DecisionModelMeterObservationHandler(MeterRegistry meterRegistry) {
		this.meterRegistry = meterRegistry;
	}

	@Override
	public void onStop(DecisionModelObservationContext context) {
		DecisionResponse response = context.getResponse();
		if (response != null) {
			ModelUsageMetricsGenerator.generate(response.getMetadata().getUsage(), context, this.meterRegistry);
		}
	}

	@Override
	public boolean supportsContext(Observation.Context context) {
		return context instanceof DecisionModelObservationContext;
	}

}
