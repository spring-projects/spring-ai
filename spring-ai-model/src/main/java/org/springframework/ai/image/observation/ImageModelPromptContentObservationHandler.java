/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.image.observation;

import java.util.StringJoiner;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationHandler;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import org.springframework.util.CollectionUtils;

/**
 * Handler for emitting image prompt content to logs.
 *
 * @author Thomas Vitale
 * @author Jonatan Ivanov
 * @since 1.0.0
 */
public class ImageModelPromptContentObservationHandler implements ObservationHandler<ImageModelObservationContext> {

	private static final Log logger = LogFactory.getLog(ImageModelPromptContentObservationHandler.class);

	@Override
	public void onStop(ImageModelObservationContext context) {
		if (!CollectionUtils.isEmpty(context.getRequest().getInstructions())) {
			StringJoiner promptMessagesJoiner = new StringJoiner(", ", "[", "]");
			context.getRequest()
				.getInstructions()
				.forEach(message -> promptMessagesJoiner.add("\"" + message.getText() + "\""));

			if (logger.isInfoEnabled()) {
				logger.info("Image Model Prompt Content:\n" + promptMessagesJoiner);
			}
		}
	}

	@Override
	public boolean supportsContext(Observation.Context context) {
		return context instanceof ImageModelObservationContext;
	}

}
