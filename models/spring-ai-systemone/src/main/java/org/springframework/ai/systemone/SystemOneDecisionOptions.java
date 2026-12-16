/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.systemone;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.decision.DefaultDecisionOptions;

/**
 * Options for a {@link SystemOneDecisionModel}: the model name. The connection, that is
 * the base URL, the API key, the timeout and the retry policy, belongs to the
 * {@code SystemOneClient} the model is built with, since the System One protocol takes
 * nothing else per request.
 *
 * @author Christian Tzolov
 * @since 2.1.0
 */
public class SystemOneDecisionOptions extends DefaultDecisionOptions {

	protected SystemOneDecisionOptions(@Nullable String model) {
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
		return "SystemOneDecisionOptions{model='" + getModel() + "'}";
	}

	public static class Builder extends DefaultDecisionOptions.Builder<Builder> {

		@Override
		public SystemOneDecisionOptions build() {
			return new SystemOneDecisionOptions(this.model);
		}

	}

}
