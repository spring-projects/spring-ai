/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.audio.transcription.observation;

import java.util.Objects;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationHandler;

import org.springframework.ai.model.observation.ModelUsageMetricsGenerator;

/**
 * Handler for generating metrics from transcription model observations.
 *
 * @author Olivier Le Quellec
 * @since 2.0.2
 */
public class TranscriptionModelMeterObservationHandler
		implements ObservationHandler<TranscriptionModelObservationContext> {

	private final MeterRegistry meterRegistry;

	public TranscriptionModelMeterObservationHandler(MeterRegistry meterRegistry) {
		this.meterRegistry = meterRegistry;
	}

	@Override
	public void onStop(TranscriptionModelObservationContext context) {
		if (Objects.nonNull(context.getResponse())) {
			ModelUsageMetricsGenerator.generate(context.getResponse().getMetadata().getUsage(), context,
					this.meterRegistry);
		}
	}

	@Override
	public boolean supportsContext(Observation.Context context) {
		return context instanceof TranscriptionModelObservationContext;
	}

}
