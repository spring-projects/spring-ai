/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.observation;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationConvention;

/**
 * A {@link ObservationConvention} for {@link VectorStoreObservationContext}.
 *
 * @author Christian Tzolov
 * @since 1.0.0
 */

public interface VectorStoreObservationConvention extends ObservationConvention<VectorStoreObservationContext> {

	@Override
	default boolean supportsContext(Observation.Context context) {
		return context instanceof VectorStoreObservationContext;
	}

}
