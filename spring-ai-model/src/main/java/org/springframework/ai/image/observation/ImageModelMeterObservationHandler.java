/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.image.observation;

import java.util.Objects;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationHandler;

import org.springframework.ai.model.observation.ModelUsageMetricsGenerator;

/**
 * Handler for generating metrics from image model observations.
 *
 * @author Olivier Le Quellec
 * @since 2.0.3
 */
public class ImageModelMeterObservationHandler implements ObservationHandler<ImageModelObservationContext> {

	private final MeterRegistry meterRegistry;

	public ImageModelMeterObservationHandler(MeterRegistry meterRegistry) {
		this.meterRegistry = meterRegistry;
	}

	@Override
	public void onStop(ImageModelObservationContext context) {
		if (Objects.nonNull(context.getResponse()) && Objects.nonNull(context.getResponse().getMetadata())
				&& Objects.nonNull(context.getResponse().getMetadata().getUsage())) {
			ModelUsageMetricsGenerator.generate(context.getResponse().getMetadata().getUsage(), context,
					this.meterRegistry);
		}
	}

	@Override
	public boolean supportsContext(Observation.Context context) {
		return context instanceof ImageModelObservationContext;
	}

}
