/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.ollama.decision;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.decision.DecisionOptions;
import org.springframework.ai.decision.DefaultDecisionOptions;

/**
 * A {@link DecisionOptions} implementation for Ollama.
 *
 * @author Thomas Vitale
 * @since 2.1.0
 */
public class OllamaDecisionOptions extends DefaultDecisionOptions {

	protected OllamaDecisionOptions(@Nullable String model) {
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
		return "OllamaDecisionOptions{model='" + getModel() + "'}";
	}

	public static class Builder extends DefaultDecisionOptions.Builder<Builder> {

		@Override
		public OllamaDecisionOptions build() {
			return new OllamaDecisionOptions(this.model);
		}

	}

}
