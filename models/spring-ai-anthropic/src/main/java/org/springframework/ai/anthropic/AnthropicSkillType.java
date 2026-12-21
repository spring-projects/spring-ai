/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.anthropic;

/**
 * Enum representing the type of a Claude Skill.
 *
 * @author Soby Chacko
 */
public enum AnthropicSkillType {

	/**
	 * Pre-built skills provided by Anthropic (xlsx, pptx, docx, pdf).
	 */
	ANTHROPIC("anthropic"),

	/**
	 * Custom skills uploaded to the workspace.
	 */
	CUSTOM("custom");

	private final String value;

	AnthropicSkillType(String value) {
		this.value = value;
	}

	public String getValue() {
		return this.value;
	}

}
