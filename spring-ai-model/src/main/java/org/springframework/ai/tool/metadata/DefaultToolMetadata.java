/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.tool.metadata;

/**
 * Default implementation of {@link ToolMetadata}.
 *
 * @author Thomas Vitale
 * @since 1.0.0
 */
public record DefaultToolMetadata(boolean returnDirect) implements ToolMetadata {

	public static Builder builder() {
		return new Builder();
	}

	public static final class Builder {

		private boolean returnDirect = false;

		private Builder() {
		}

		public Builder returnDirect(boolean returnDirect) {
			this.returnDirect = returnDirect;
			return this;
		}

		public ToolMetadata build() {
			return new DefaultToolMetadata(this.returnDirect);
		}

	}

}
