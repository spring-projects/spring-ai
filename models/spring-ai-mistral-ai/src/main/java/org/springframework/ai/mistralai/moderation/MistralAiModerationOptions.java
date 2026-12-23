/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mistralai.moderation;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.mistralai.api.MistralAiModerationApi;
import org.springframework.ai.moderation.ModerationOptions;

/**
 * @author Ricken Bazolo
 * @author Sebastien Deleuze
 */
public class MistralAiModerationOptions implements ModerationOptions {

	private static final String DEFAULT_MODEL = MistralAiModerationApi.Model.MISTRAL_MODERATION.getValue();

	/**
	 * The model to use for moderation generation.
	 */
	private final String model;

	protected MistralAiModerationOptions(@Nullable String model) {
		this.model = (model != null ? model : DEFAULT_MODEL);
	}

	public static MistralAiModerationOptions.Builder builder() {
		return new Builder();
	}

	@Override
	public String getModel() {
		return this.model;
	}

	public static final class Builder {

		private @Nullable String model;

		private Builder() {
		}

		public Builder model(@Nullable String model) {
			this.model = model;
			return this;
		}

		public MistralAiModerationOptions build() {
			return new MistralAiModerationOptions(this.model);
		}

	}

}
