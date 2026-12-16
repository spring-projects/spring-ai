/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.google.genai.autoconfigure.chat;

import org.springframework.ai.google.genai.GoogleGenAiChatModel;
import org.springframework.boot.autoconfigure.condition.ConditionMessage;
import org.springframework.boot.autoconfigure.condition.ConditionOutcome;
import org.springframework.boot.autoconfigure.condition.SpringBootCondition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;

/**
 * Condition that checks if the GoogleGenAiCachedContentService can be created.
 *
 * @author Dan Dobrin
 * @since 1.1.0
 */
public class CachedContentServiceCondition extends SpringBootCondition {

	@Override
	public ConditionOutcome getMatchOutcome(ConditionContext context, AnnotatedTypeMetadata metadata) {
		try {
			if (context.getBeanFactory() == null) {
				return ConditionOutcome.noMatch(
						ConditionMessage.forCondition("CachedContentService").because("BeanFactory is not available"));
			}

			// Check if GoogleGenAiChatModel bean exists
			if (!context.getBeanFactory().containsBean("googleGenAiChatModel")) {
				return ConditionOutcome.noMatch(ConditionMessage.forCondition("CachedContentService")
					.didNotFind("GoogleGenAiChatModel bean")
					.atAll());
			}

			// Get the chat model bean
			GoogleGenAiChatModel chatModel = context.getBeanFactory().getBean(GoogleGenAiChatModel.class);

			// Check if cached content service is available
			if (chatModel.getCachedContentService() == null) {
				return ConditionOutcome.noMatch(ConditionMessage.forCondition("CachedContentService")
					.because("chat model's cached content service is null"));
			}

			return ConditionOutcome
				.match(ConditionMessage.forCondition("CachedContentService").found("cached content service").atAll());
		}
		catch (Exception e) {
			return ConditionOutcome.noMatch(ConditionMessage.forCondition("CachedContentService")
				.because("error checking condition: " + e.getMessage()));
		}
	}

}
