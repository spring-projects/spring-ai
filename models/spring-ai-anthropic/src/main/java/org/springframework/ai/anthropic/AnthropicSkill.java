/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.anthropic;

import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import org.jspecify.annotations.Nullable;

/**
 * Enum representing the pre-built Anthropic Skills available for Claude.
 *
 * @author Soby Chacko
 */
public enum AnthropicSkill {

	/**
	 * Excel spreadsheet generation and manipulation.
	 */
	XLSX("xlsx", "Excel spreadsheet generation"),

	/**
	 * PowerPoint presentation creation.
	 */
	PPTX("pptx", "PowerPoint presentation creation"),

	/**
	 * Word document generation.
	 */
	DOCX("docx", "Word document generation"),

	/**
	 * PDF document creation.
	 */
	PDF("pdf", "PDF document creation");

	private static final Map<String, AnthropicSkill> BY_ID;

	static {
		Map<String, AnthropicSkill> map = new HashMap<>();
		for (AnthropicSkill skill : values()) {
			map.put(skill.skillId.toLowerCase(Locale.ROOT), skill);
		}
		BY_ID = Collections.unmodifiableMap(map);
	}

	private final String skillId;

	private final String description;

	AnthropicSkill(String skillId, String description) {
		this.skillId = skillId;
		this.description = description;
	}

	/**
	 * Look up a pre-built Anthropic skill by its ID.
	 * @param skillId the skill ID (e.g., "xlsx", "pptx", "docx", "pdf")
	 * @return the matching skill, or null if not found
	 */
	public static @Nullable AnthropicSkill fromId(@Nullable String skillId) {
		if (skillId == null) {
			return null;
		}
		return BY_ID.get(skillId.toLowerCase(Locale.ROOT));
	}

	public String getSkillId() {
		return this.skillId;
	}

	public String getDescription() {
		return this.description;
	}

	/**
	 * Convert to an {@link AnthropicSkillRecord} with latest version.
	 * @return skill record
	 */
	public AnthropicSkillRecord toSkill() {
		return new AnthropicSkillRecord(AnthropicSkillType.ANTHROPIC, this.skillId, "latest");
	}

	/**
	 * Convert to an {@link AnthropicSkillRecord} with specific version.
	 * @param version version string
	 * @return skill record
	 */
	public AnthropicSkillRecord toSkill(String version) {
		return new AnthropicSkillRecord(AnthropicSkillType.ANTHROPIC, this.skillId, version);
	}

}
