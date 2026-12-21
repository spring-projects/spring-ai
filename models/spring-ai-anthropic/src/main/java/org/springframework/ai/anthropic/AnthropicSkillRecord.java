/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.anthropic;

import java.util.Map;

import org.jspecify.annotations.Nullable;

import org.springframework.util.Assert;

/**
 * Represents a Claude Skill - either pre-built Anthropic skill or custom skill. Skills
 * are collections of instructions, scripts, and resources that extend Claude's
 * capabilities for specific domains.
 *
 * @author Soby Chacko
 */
public class AnthropicSkillRecord {

	private final AnthropicSkillType type;

	private final String skillId;

	private final String version;

	/**
	 * Create a skill with a specific version.
	 * @param type skill type
	 * @param skillId skill identifier
	 * @param version version string (e.g., "latest", "20251013")
	 */
	public AnthropicSkillRecord(AnthropicSkillType type, String skillId, String version) {
		Assert.notNull(type, "Skill type cannot be null");
		Assert.hasText(skillId, "Skill ID cannot be empty");
		Assert.hasText(version, "Version cannot be empty");
		this.type = type;
		this.skillId = skillId;
		this.version = version;
	}

	/**
	 * Create a skill with default "latest" version.
	 * @param type skill type
	 * @param skillId skill identifier
	 */
	public AnthropicSkillRecord(AnthropicSkillType type, String skillId) {
		this(type, skillId, "latest");
	}

	public AnthropicSkillType getType() {
		return this.type;
	}

	public String getSkillId() {
		return this.skillId;
	}

	public String getVersion() {
		return this.version;
	}

	/**
	 * Convert to a map suitable for JSON serialization via {@code JsonValue.from()}.
	 * @return map with type, skill_id, and version keys
	 */
	public Map<String, Object> toJsonMap() {
		return Map.of("type", this.type.getValue(), "skill_id", this.skillId, "version", this.version);
	}

	public static Builder builder() {
		return new Builder();
	}

	public static final class Builder {

		private @Nullable AnthropicSkillType type;

		private @Nullable String skillId;

		private String version = "latest";

		public Builder type(AnthropicSkillType type) {
			this.type = type;
			return this;
		}

		public Builder skillId(String skillId) {
			this.skillId = skillId;
			return this;
		}

		public Builder version(String version) {
			this.version = version;
			return this;
		}

		public AnthropicSkillRecord build() {
			Assert.notNull(this.type, "Skill type cannot be null");
			Assert.hasText(this.skillId, "Skill ID cannot be empty");
			return new AnthropicSkillRecord(this.type, this.skillId, this.version);
		}

	}

}
