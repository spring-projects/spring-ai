/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.audio.transcription.observation;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationConvention;

/**
 * Interface for an {@link ObservationConvention} for transcription model exchanges.
 *
 * @author Christian Tzolov
 * @author Olivier Le Quellec
 * @since 2.0.2
 */
public interface TranscriptionModelObservationConvention
		extends ObservationConvention<TranscriptionModelObservationContext> {

	@Override
	default boolean supportsContext(Observation.Context context) {
		return context instanceof TranscriptionModelObservationContext;
	}

}
