/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.audio.tts.observation;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationConvention;

/**
 * Interface for an {@link ObservationConvention} for text-to-speech model exchanges.
 *
 * @author Olivier Le Quellec
 * @author Christian Tzolov
 * @since 2.0.2
 */
public interface TextToSpeechModelObservationConvention
		extends ObservationConvention<TextToSpeechModelObservationContext> {

	@Override
	default boolean supportsContext(Observation.Context context) {
		return context instanceof TextToSpeechModelObservationContext;
	}

}
