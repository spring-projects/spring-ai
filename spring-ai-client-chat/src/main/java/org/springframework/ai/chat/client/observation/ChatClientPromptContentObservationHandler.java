/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.client.observation;

import java.util.HashMap;
import java.util.Map;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationHandler;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import org.springframework.ai.observation.ObservabilityHelper;
import org.springframework.util.CollectionUtils;

/**
 * Handler for emitting the chat client prompt content to logs.
 *
 * @author Thomas Vitale
 * @author Jonatan Ivanov
 * @since 1.0.0
 */
public class ChatClientPromptContentObservationHandler implements ObservationHandler<ChatClientObservationContext> {

	private static final Log logger = LogFactory.getLog(ChatClientPromptContentObservationHandler.class);

	@Override
	public void onStop(ChatClientObservationContext context) {
		if (logger.isInfoEnabled()) {
			logger
				.info("Chat Client Prompt Content:\n" + ObservabilityHelper.concatenateEntries(processPrompt(context)));
		}
	}

	private Map<String, Object> processPrompt(ChatClientObservationContext context) {
		if (CollectionUtils.isEmpty(context.getRequest().prompt().getInstructions())) {
			return Map.of();
		}

		var messages = new HashMap<String, Object>();
		context.getRequest()
			.prompt()
			.getInstructions()
			.forEach(message -> messages.put(message.getMessageType().getValue(), message.getText()));
		return messages;
	}

	@Override
	public boolean supportsContext(Observation.Context context) {
		return context instanceof ChatClientObservationContext;
	}

}
