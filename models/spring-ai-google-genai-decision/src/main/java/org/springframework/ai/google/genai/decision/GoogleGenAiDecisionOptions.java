/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.google.genai.decision;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.decision.DefaultDecisionOptions;

/**
 * Options for a {@link GoogleGenAiDecisionModel}: the model name. The Gemini Decisions
 * API takes nothing else per request, and the connection belongs to the
 * {@link GoogleGenAiDecisionConnectionDetails} the model is built with. The model name is
 * left unset here; {@link GoogleGenAiDecisionModel} applies {@link #DEFAULT_MODEL} to its
 * default options when they name none, so that options given at runtime only override
 * what they set.
 *
 * @author Christian Tzolov
 * @since 2.1.1
 */
public class GoogleGenAiDecisionOptions extends DefaultDecisionOptions {

	/**
	 * The model a {@link GoogleGenAiDecisionModel} uses unless another one is configured.
	 */
	public static final String DEFAULT_MODEL = "gemini-decision-1";

	protected GoogleGenAiDecisionOptions(@Nullable String model) {
		super(model);
	}

	public static Builder builder() {
		return new Builder();
	}

	@Override
	public Builder mutate() {
		return builder().model(getModel());
	}

	@Override
	public String toString() {
		return "GoogleGenAiDecisionOptions{model='" + getModel() + "'}";
	}

	public static class Builder extends DefaultDecisionOptions.Builder<Builder> {

		@Override
		public GoogleGenAiDecisionOptions build() {
			return new GoogleGenAiDecisionOptions(this.model);
		}

	}

}
