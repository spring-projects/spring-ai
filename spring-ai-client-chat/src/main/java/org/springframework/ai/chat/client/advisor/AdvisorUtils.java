/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.client.advisor;

import java.util.function.Predicate;

import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.util.StringUtils;

/**
 * Utilities to work with advisors.
 *
 * @author Christian Tzolov
 */
public final class AdvisorUtils {

	private AdvisorUtils() {
	}

	/**
	 * Checks whether the provided {@link ChatClientResponse} contains a
	 * {@link ChatResponse} with at least one result having a non-empty finish reason in
	 * its metadata.
	 */
	public static Predicate<ChatClientResponse> onFinishReason() {
		return chatClientResponse -> {
			ChatResponse chatResponse = chatClientResponse.chatResponse();
			return chatResponse != null && chatResponse.getResults() != null
					&& chatResponse.getResults()
						.stream()
						.anyMatch(result -> result != null && result.getMetadata() != null
								&& StringUtils.hasText(result.getMetadata().getFinishReason()));
		};
	}

}
