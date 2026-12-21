/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.image.observation;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationConvention;

/**
 * Interface for an {@link ObservationConvention} for image model exchanges.
 *
 * @author Thomas Vitale
 * @since 1.0.0
 */
public interface ImageModelObservationConvention extends ObservationConvention<ImageModelObservationContext> {

	@Override
	default boolean supportsContext(Observation.Context context) {
		return context instanceof ImageModelObservationContext;
	}

}
