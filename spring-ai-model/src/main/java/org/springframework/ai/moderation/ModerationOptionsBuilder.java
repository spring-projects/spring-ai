/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.moderation;

import org.jspecify.annotations.Nullable;

/**
 * A builder class for creating instances of ModerationOptions. Use the builder() method
 * to obtain a new instance of ModerationOptionsBuilder. Use the withModel() method to set
 * the model for moderation. Use the build() method to build the ModerationOptions
 * instance.
 *
 * @author Ahmed Yousri
 * @since 1.0.0
 */
public final class ModerationOptionsBuilder {

	private final ModerationModelOptionsImpl options = new ModerationModelOptionsImpl();

	private ModerationOptionsBuilder() {

	}

	public static ModerationOptionsBuilder builder() {
		return new ModerationOptionsBuilder();
	}

	public ModerationOptionsBuilder model(String model) {
		this.options.setModel(model);
		return this;
	}

	public ModerationOptions build() {
		return this.options;
	}

	private class ModerationModelOptionsImpl implements ModerationOptions {

		private @Nullable String model;

		@Override
		public @Nullable String getModel() {
			return this.model;
		}

		public void setModel(String model) {
			this.model = model;
		}

	}

}
