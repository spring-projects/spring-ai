/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.ollama.autoconfigure;

/**
 * Ollama think properties.
 *
 * @author Sebastien Deleuze
 * @since 2.0
 */
public enum OllamaThinkProperties {

	TRUE("true"), FALSE("false"), HIGH("high"), MEDIUM("medium"), LOW("low");

	private final String value;

	OllamaThinkProperties(String value) {
		this.value = value;
	}

	public String getValue() {
		return this.value;
	}

}
