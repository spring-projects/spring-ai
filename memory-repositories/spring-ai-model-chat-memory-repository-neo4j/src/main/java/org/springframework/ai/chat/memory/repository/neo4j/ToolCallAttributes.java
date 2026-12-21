/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.memory.repository.neo4j;

/*
 * @author Enrico Rampazzo
 */
public enum ToolCallAttributes implements AttributeGetter {

	ID("id"), NAME("name"), ARGUMENTS("arguments"), TYPE("type"), IDX("idx");

	private final String value;

	ToolCallAttributes(String value) {
		this.value = value;
	}

	public String getValue() {
		return this.value;
	}

}
