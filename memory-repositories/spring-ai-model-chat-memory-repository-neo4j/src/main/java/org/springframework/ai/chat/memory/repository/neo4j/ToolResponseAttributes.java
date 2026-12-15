/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.memory.repository.neo4j;

/*
 * @author Enrico Rampazzo
 */
public enum ToolResponseAttributes implements AttributeGetter {

	IDX("idx"), RESPONSE_DATA("responseData"), NAME("name"), ID("id");

	private final String value;

	ToolResponseAttributes(String value) {
		this.value = value;
	}

	public String getValue() {
		return this.value;
	}

}
