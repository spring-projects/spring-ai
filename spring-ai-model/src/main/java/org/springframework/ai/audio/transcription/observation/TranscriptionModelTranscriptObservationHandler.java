/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.audio.transcription.observation;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationHandler;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import org.springframework.ai.audio.transcription.AudioTranscriptionResponse;
import org.springframework.util.StringUtils;

/**
 * Handler for emitting the transcript a transcription model returned to logs. The audio
 * given to the model is never read or logged: it may be a stream the model consumes once.
 *
 * @author Christian Tzolov
 * @since 2.0.2
 */
public class TranscriptionModelTranscriptObservationHandler
		implements ObservationHandler<TranscriptionModelObservationContext> {

	private static final Log logger = LogFactory.getLog(TranscriptionModelTranscriptObservationHandler.class);

	@Override
	public void onStop(TranscriptionModelObservationContext context) {
		AudioTranscriptionResponse response = context.getResponse();
		if (response == null) {
			return;
		}
		String transcript = response.getResult().getOutput();
		if (StringUtils.hasText(transcript) && logger.isInfoEnabled()) {
			logger.info("Transcription Model Transcript:\n" + transcript);
		}
	}

	@Override
	public boolean supportsContext(Observation.Context context) {
		return context instanceof TranscriptionModelObservationContext;
	}

}
