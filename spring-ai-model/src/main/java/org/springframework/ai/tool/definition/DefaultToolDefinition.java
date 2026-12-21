/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.tool.definition;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.util.ParsingUtils;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

/**
 * Default implementation of {@link ToolDefinition}.
 *
 * @author Thomas Vitale
 * @since 1.0.0
 */
public record DefaultToolDefinition(String name, String description, String inputSchema) implements ToolDefinition {

	public DefaultToolDefinition {
		Assert.hasText(name, "name cannot be null or empty");
		Assert.hasText(description, "description cannot be null or empty");
		Assert.hasText(inputSchema, "inputSchema cannot be null or empty");
	}

	public static Builder builder() {
		return new Builder();
	}

	public static final class Builder {

		private @Nullable String name;

		private @Nullable String description;

		private @Nullable String inputSchema;

		private Builder() {
		}

		public Builder name(String name) {
			this.name = name;
			return this;
		}

		public Builder description(String description) {
			this.description = description;
			return this;
		}

		public Builder inputSchema(String inputSchema) {
			this.inputSchema = inputSchema;
			return this;
		}

		public ToolDefinition build() {
			Assert.state(this.name != null, "toolName cannot be null or empty");
			if (!StringUtils.hasText(this.description)) {
				this.description = ParsingUtils.reConcatenateCamelCase(this.name, " ");
			}
			Assert.state(this.description != null, "toolDescription cannot be null or empty");
			Assert.state(this.inputSchema != null, "inputSchema cannot be null or empty");
			return new DefaultToolDefinition(this.name, this.description, this.inputSchema);
		}

	}

}
