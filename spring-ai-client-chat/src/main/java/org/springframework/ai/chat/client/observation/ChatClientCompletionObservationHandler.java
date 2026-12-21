/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.client.observation;

import java.util.List;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationHandler;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.observation.ObservabilityHelper;
import org.springframework.util.StringUtils;

/**
 * Handler for emitting the chat client completion content to logs.
 *
 * @author Jonatan Ivanov
 * @since 1.1.0
 */
public class ChatClientCompletionObservationHandler implements ObservationHandler<ChatClientObservationContext> {

	private static final Log logger = LogFactory.getLog(ChatClientCompletionObservationHandler.class);

	@Override
	public void onStop(ChatClientObservationContext context) {
		if (logger.isInfoEnabled()) {
			logger.info("Chat Client Completion:\n" + ObservabilityHelper.concatenateStrings(completion(context)));
		}
	}

	private List<String> completion(ChatClientObservationContext context) {
		if (context.getResponse() == null || context.getResponse().chatResponse() == null) {
			return List.of();
		}

		return context.getResponse()
			.chatResponse()
			.getResults()
			.stream()
			.map(Generation::getOutput)
			.map(Message::getText)
			.filter(StringUtils::hasText)
			.toList();
	}

	@Override
	public boolean supportsContext(Observation.Context context) {
		return context instanceof ChatClientObservationContext;
	}

}
