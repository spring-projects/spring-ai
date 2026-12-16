/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.openai.responses;

import org.jspecify.annotations.Nullable;

/**
 * Thrown when the Responses API reports a failed response, or emits an {@code error}
 * event mid-stream. Unlike a transport failure, this means the request reached the model
 * and the model run itself did not complete.
 *
 * @author Dimitar Proynov
 * @since 2.1.0
 */
public class OpenAiResponsesException extends RuntimeException {

	private final @Nullable String code;

	public OpenAiResponsesException(@Nullable String code, String message) {
		super(code != null ? "[" + code + "] " + message : message);
		this.code = code;
	}

	/**
	 * Return the OpenAI error code, or {@code null} if the error carried none.
	 */
	public @Nullable String getCode() {
		return this.code;
	}

}
