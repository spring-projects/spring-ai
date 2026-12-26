/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.ollama.api.common;

import org.springframework.ai.observation.conventions.AiProvider;

/**
 * Common value constants for Ollama api.
 *
 * @author Jonghoon Park
 */
public final class OllamaApiConstants {

	public static final String DEFAULT_BASE_URL = "http://localhost:11434";

	public static final String PROVIDER_NAME = AiProvider.OLLAMA.value();

	private OllamaApiConstants() {

	}

}
