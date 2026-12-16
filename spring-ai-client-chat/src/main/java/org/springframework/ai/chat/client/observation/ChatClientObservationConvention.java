/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.client.observation;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationConvention;

/**
 * Interface for an {@link ObservationConvention} for chat client workflows.
 *
 * @author Christian Tzolov
 * @since 1.0.0
 */
public interface ChatClientObservationConvention extends ObservationConvention<ChatClientObservationContext> {

	@Override
	default boolean supportsContext(Observation.Context context) {
		return context instanceof ChatClientObservationContext;
	}

}
