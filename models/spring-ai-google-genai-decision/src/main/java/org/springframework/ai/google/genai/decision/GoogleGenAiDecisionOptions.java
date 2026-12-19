/*
 * Copyright 2023-present the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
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
