/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.memory.repository.neo4j;

/**
 * @author Enrico Rampazzo
 */
public enum MediaAttributes implements AttributeGetter {

	ID("id"), MIME_TYPE("mimeType"), DATA("data"), NAME("name"), URL("url"), IDX("idx");

	private final String value;

	MediaAttributes(String value) {
		this.value = value;
	}

	public String getValue() {
		return this.value;
	}

}
