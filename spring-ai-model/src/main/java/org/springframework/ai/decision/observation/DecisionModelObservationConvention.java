/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.decision.observation;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationConvention;

/**
 * Interface for an {@link ObservationConvention} for decision model exchanges.
 *
 * @author Thomas Vitale
 * @since 2.1.0
 */
public interface DecisionModelObservationConvention extends ObservationConvention<DecisionModelObservationContext> {

	@Override
	default boolean supportsContext(Observation.Context context) {
		return context instanceof DecisionModelObservationContext;
	}

}
