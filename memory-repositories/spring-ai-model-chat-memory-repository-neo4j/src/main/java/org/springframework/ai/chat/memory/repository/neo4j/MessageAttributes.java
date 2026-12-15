/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.memory.repository.neo4j;

/**
 * @author Enrico Rampazzo
 */
public enum MessageAttributes implements AttributeGetter {

	TEXT_CONTENT("textContent"), MESSAGE_TYPE("messageType");

	private final String value;

	public String getValue() {
		return this.value;
	}

	MessageAttributes(String value) {
		this.value = value;
	}

}
