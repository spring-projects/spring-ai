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

package org.springframework.ai.openai;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.openai.client.OpenAIClient;
import com.openai.core.RequestOptions;
import com.openai.models.moderations.ModerationCreateParams;
import com.openai.models.moderations.ModerationCreateResponse;
import io.micrometer.observation.ObservationRegistry;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.jspecify.annotations.Nullable;

import org.springframework.ai.moderation.Categories;
import org.springframework.ai.moderation.CategoryScores;
import org.springframework.ai.moderation.Generation;
import org.springframework.ai.moderation.Moderation;
import org.springframework.ai.moderation.ModerationModel;
import org.springframework.ai.moderation.ModerationPrompt;
import org.springframework.ai.moderation.ModerationResponse;
import org.springframework.ai.moderation.ModerationResult;
import org.springframework.ai.openai.http.okhttp.OpenAiHttpClientBuilderCustomizer;
import org.springframework.ai.openai.setup.OpenAiSetup;
import org.springframework.util.Assert;
import org.springframework.util.CollectionUtils;

/**
 * OpenAI SDK Moderation Model implementation.
 * <p>
 * This model provides content moderation capabilities using the OpenAI Moderation API
 * through the official OpenAI Java SDK.
 *
 * @author Ahmed Yousri
 * @author Ilayaperumal Gopinathan
 * @author Sebastien Deleuze
 * @author Thomas Vitale
 * @author guan xu
 */
public final class OpenAiModerationModel implements ModerationModel {

	private static final Log logger = LogFactory.getLog(OpenAiModerationModel.class);

	private final OpenAIClient openAiClient;

	private final OpenAiModerationOptions options;

	private OpenAiModerationModel(Builder builder) {
		this.options = Objects.requireNonNullElseGet(builder.options,
				() -> OpenAiModerationOptions.builder()
					.model(OpenAiModerationOptions.DEFAULT_MODERATION_MODEL)
					.build());

		this.openAiClient = Objects.requireNonNullElseGet(builder.openAiClient,
				() -> OpenAiSetup.setupSyncClient(this.options.getBaseUrl(), this.options.getApiKey(),
						this.options.getCredential(), this.options.getMicrosoftDeploymentName(),
						this.options.getMicrosoftFoundryServiceVersion(), this.options.getOrganizationId(),
						this.options.isMicrosoftFoundry(), this.options.isGitHubModels(), this.options.getModel(),
						Objects.requireNonNullElse(this.options.getTimeout(), AbstractOpenAiOptions.DEFAULT_TIMEOUT),
						this.options.getMaxRetries(), this.options.getProxy(), this.options.getCustomHeaders(),
						ObservationRegistry.NOOP, null, builder.httpClientCustomizers));
	}

	public static Builder builder() {
		return new Builder();
	}

	public Builder mutate() {
		return new Builder(this);
	}

	@Override
	public ModerationResponse call(ModerationPrompt moderationPrompt) {
		String text = moderationPrompt.getInstructions().getText();

		// Merge request options with default options
		OpenAiModerationOptions options = OpenAiModerationOptions.builder()
			.from(this.options)
			.merge(moderationPrompt.getOptions())
			.build();

		ModerationCreateParams.Builder builder = ModerationCreateParams.builder()
			.input(ModerationCreateParams.Input.ofString(text));

		String model;
		if (options.getDeploymentName() != null) {
			model = options.getDeploymentName();
		}
		else {
			model = options.getModel();
		}
		Assert.notNull(model, "Model must not be null");
		builder.model(com.openai.models.moderations.ModerationModel.of(model));

		if (!CollectionUtils.isEmpty(options.getCustomHeaders())) {
			options.getCustomHeaders().forEach(builder::putAdditionalHeader);
		}

		ModerationCreateParams params = builder.build();

		RequestOptions requestOptions = this.buildRequestOptions(options);

		ModerationCreateResponse response = this.openAiClient.moderations().create(params, requestOptions);

		return convertResponse(response);
	}

	/**
	 * Creates a RequestOptions instance from the given moderation options.
	 * @param options the moderation options
	 * @return a RequestOptions instance
	 */
	private RequestOptions buildRequestOptions(OpenAiModerationOptions options) {
		Assert.notNull(options, "Options cannot be null");
		RequestOptions.Builder requestOptionsBuilder = RequestOptions.builder();
		if (options.getTimeout() != null) {
			requestOptionsBuilder.timeout(options.getTimeout());
		}
		return requestOptionsBuilder.build();
	}

	private ModerationResponse convertResponse(ModerationCreateResponse response) {
		if (response == null) {
			logger.warn("No moderation response returned");
			return new ModerationResponse(null);
		}

		List<ModerationResult> moderationResults = new ArrayList<>();

		for (com.openai.models.moderations.Moderation result : response.resultsOrThrow()) {
			Categories categories = Categories.builder()
				.sexual(result.categoriesOrThrow().sexualOrThrow())
				.hate(result.categoriesOrThrow().hateOrThrow())
				.harassment(result.categoriesOrThrow().harassmentOrThrow())
				.selfHarm(result.categoriesOrThrow().selfHarmOrThrow())
				.sexualMinors(result.categoriesOrThrow().sexualMinorsOrThrow())
				.hateThreatening(result.categoriesOrThrow().hateThreateningOrThrow())
				.violenceGraphic(result.categoriesOrThrow().violenceGraphicOrThrow())
				.selfHarmIntent(result.categoriesOrThrow().selfHarmIntentOrThrow())
				.selfHarmInstructions(result.categoriesOrThrow().selfHarmInstructionsOrThrow())
				.harassmentThreatening(result.categoriesOrThrow().harassmentThreateningOrThrow())
				.violence(result.categoriesOrThrow().violenceOrThrow())
				.build();

			CategoryScores categoryScores = CategoryScores.builder()
				.hate(result.categoryScoresOrThrow().hateOrThrow())
				.hateThreatening(result.categoryScoresOrThrow().hateThreateningOrThrow())
				.harassment(result.categoryScoresOrThrow().harassmentOrThrow())
				.harassmentThreatening(result.categoryScoresOrThrow().harassmentThreateningOrThrow())
				.selfHarm(result.categoryScoresOrThrow().selfHarmOrThrow())
				.selfHarmIntent(result.categoryScoresOrThrow().selfHarmIntentOrThrow())
				.selfHarmInstructions(result.categoryScoresOrThrow().selfHarmInstructionsOrThrow())
				.sexual(result.categoryScoresOrThrow().sexualOrThrow())
				.sexualMinors(result.categoryScoresOrThrow().sexualMinorsOrThrow())
				.violence(result.categoryScoresOrThrow().violenceOrThrow())
				.violenceGraphic(result.categoryScoresOrThrow().violenceGraphicOrThrow())
				.build();

			ModerationResult moderationResult = ModerationResult.builder()
				.categories(categories)
				.categoryScores(categoryScores)
				.flagged(result.flaggedOrThrow())
				.build();

			moderationResults.add(moderationResult);
		}

		Moderation moderation = Moderation.builder()
			.id(response.idOrThrow())
			.model(response.modelOrThrow())
			.results(moderationResults)
			.build();

		return new ModerationResponse(new Generation(moderation));
	}

	public OpenAiModerationOptions getOptions() {
		return this.options;
	}

	public static final class Builder {

		private @Nullable OpenAIClient openAiClient;

		private @Nullable OpenAiModerationOptions options;

		private List<OpenAiHttpClientBuilderCustomizer> httpClientCustomizers = new ArrayList<>();

		private Builder() {
		}

		private Builder(OpenAiModerationModel model) {
			this.openAiClient = model.openAiClient;
			this.options = model.options;
		}

		public Builder openAiClient(OpenAIClient openAiClient) {
			this.openAiClient = openAiClient;
			return this;
		}

		public Builder options(OpenAiModerationOptions options) {
			this.options = options;
			return this;
		}

		/**
		 * Registers an {@link OpenAiHttpClientBuilderCustomizer} that mutates the
		 * underlying OkHttp client builder before the OpenAI clients are constructed. Use
		 * this to attach OkHttp interceptors (e.g. OAuth2 bearer-token injection), swap
		 * the dispatcher executor, or tweak any other OkHttp setting. Customizers are
		 * applied in the order they are registered, after Spring AI's own defaults, so
		 * user code wins.
		 */
		public Builder httpClientBuilderCustomizer(OpenAiHttpClientBuilderCustomizer customizer) {
			Assert.notNull(customizer, "customizer cannot be null");
			this.httpClientCustomizers.add(customizer);
			return this;
		}

		/**
		 * Sets the full list of {@link OpenAiHttpClientBuilderCustomizer customizers} to
		 * apply, replacing any customizers registered earlier on this builder. The order
		 * of the list is preserved when invoking the customizers.
		 */
		public Builder httpClientBuilderCustomizers(List<OpenAiHttpClientBuilderCustomizer> customizers) {
			Assert.notNull(customizers, "customizers cannot be null");
			this.httpClientCustomizers = new ArrayList<>(customizers);
			return this;
		}

		public OpenAiModerationModel build() {
			return new OpenAiModerationModel(this);
		}

	}

}
