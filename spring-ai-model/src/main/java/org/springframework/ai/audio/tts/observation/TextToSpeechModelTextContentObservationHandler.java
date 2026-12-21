/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.audio.tts.observation;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationHandler;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import org.springframework.util.StringUtils;

/**
 * Handler for emitting the text given to a text-to-speech model to logs. The audio that
 * comes back is never logged.
 *
 * @author Christian Tzolov
 * @since 2.0.2
 */
public class TextToSpeechModelTextContentObservationHandler
		implements ObservationHandler<TextToSpeechModelObservationContext> {

	private static final Log logger = LogFactory.getLog(TextToSpeechModelTextContentObservationHandler.class);

	@Override
	public void onStop(TextToSpeechModelObservationContext context) {
		String text = context.getRequest().getInstructions().getText();
		if (StringUtils.hasText(text) && logger.isInfoEnabled()) {
			logger.info("Text To Speech Model Text Content:\n" + text);
		}
	}

	@Override
	public boolean supportsContext(Observation.Context context) {
		return context instanceof TextToSpeechModelObservationContext;
	}

}
