/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.google.genai.common;

import org.springframework.ai.observation.conventions.AiProvider;

/**
 * Constants for Google Gen AI.
 *
 * @author Soby Chacko
 */
public final class GoogleGenAiConstants {

	public static final String PROVIDER_NAME = AiProvider.GOOGLE_GENAI_AI.value();

	private GoogleGenAiConstants() {

	}

}
