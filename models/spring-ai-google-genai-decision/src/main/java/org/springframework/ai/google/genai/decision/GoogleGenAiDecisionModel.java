/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.google.genai.decision;

import java.io.UncheckedIOException;
import java.util.Map;
import java.util.Objects;

import com.google.auth.Retryable;
import com.google.genai.Client;
import com.google.genai.errors.GenAiIOException;
import com.google.genai.gaos.models.decisions.CreateDecisionRequest;
import com.google.genai.gaos.models.decisions.CreateDecisionResponse;
import com.google.genai.gaos.models.errors.GaosApiException;
import io.micrometer.observation.ObservationRegistry;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.jspecify.annotations.Nullable;

import org.springframework.ai.decision.DecisionModel;
import org.springframework.ai.decision.DecisionPrompt;
import org.springframework.ai.decision.DecisionResponse;
import org.springframework.ai.decision.answer.RefusalAnswer;
import org.springframework.ai.decision.observation.DecisionModelObservationContext;
import org.springframework.ai.decision.observation.DecisionModelObservationConvention;
import org.springframework.ai.decision.observation.DecisionModelObservationDocumentation;
import org.springframework.ai.decision.observation.DefaultDecisionModelObservationConvention;
import org.springframework.ai.observation.conventions.AiProvider;
import org.springframework.ai.retry.NonTransientAiException;
import org.springframework.ai.retry.TransientAiException;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

/**
 * {@link DecisionModel} backed by the Gemini Decisions API, through the Google GenAI Java
 * SDK.
 *
 * <p>
 * The API blocks a request as a whole when its safety filters reject the input. Such a
 * request is not a failure here: every question of the prompt is answered with a
 * {@link RefusalAnswer} that carries the reason. Any other error of the API is thrown as
 * a {@link NonTransientAiException}, or as a {@link TransientAiException} for a timeout,
 * a rate limit or a server error. A request that gets no answer, because the connection
 * failed or timed out, is thrown as a {@link TransientAiException} too. So is a failure
 * to refresh the Google Cloud credentials, unless they are rejected for good, which is
 * thrown as a {@link NonTransientAiException}.
 *
 * <p>
 * The model does not retry: the SDK client already does, with up to five attempts by
 * default, as the {@code HttpOptions} it is built with say.
 *
 * @author Christian Tzolov
 * @since 2.1.1
 * @see <a href="https://aistudio.google.com/docs/decisions-api">Gemini Decisions API</a>
 */
public final class GoogleGenAiDecisionModel implements DecisionModel {

	private static final Log logger = LogFactory.getLog(GoogleGenAiDecisionModel.class);

	private static final DecisionModelObservationConvention DEFAULT_OBSERVATION_CONVENTION = new DefaultDecisionModelObservationConvention();

	private final GoogleGenAiDecisionConnectionDetails connectionDetails;

	private final Client genAiClient;

	private final GoogleGenAiDecisionOptions options;

	private final ObservationRegistry observationRegistry;

	private final DecisionModelObservationConvention observationConvention;

	private GoogleGenAiDecisionModel(Builder builder) {
		Assert.state(builder.connectionDetails != null, "connectionDetails cannot be null");
		this.connectionDetails = builder.connectionDetails;
		this.genAiClient = builder.connectionDetails.getGenAiClient();
		GoogleGenAiDecisionOptions options = Objects.requireNonNullElseGet(builder.options,
				() -> GoogleGenAiDecisionOptions.builder().build());
		this.options = StringUtils.hasText(options.getModel()) ? options
				: options.mutate().model(GoogleGenAiDecisionOptions.DEFAULT_MODEL).build();
		this.observationRegistry = Objects.requireNonNullElse(builder.observationRegistry, ObservationRegistry.NOOP);
		this.observationConvention = Objects.requireNonNullElse(builder.observationConvention,
				DEFAULT_OBSERVATION_CONVENTION);
	}

	public static Builder builder() {
		return new Builder();
	}

	public Builder mutate() {
		return new Builder(this);
	}

	@Override
	public DecisionResponse call(DecisionPrompt prompt) {
		Assert.notNull(prompt, "prompt cannot be null");

		GoogleGenAiDecisionOptions.Builder optionsBuilder = this.options.mutate();
		if (prompt.getOptions() != null) {
			optionsBuilder.combineWith(prompt.getOptions().mutate());
		}
		GoogleGenAiDecisionOptions options = optionsBuilder.build();
		String model = options.getModel();
		Assert.hasText(model, "model cannot be null or empty");

		Map<String, String> keys = GoogleGenAiDecisionMapper.questionKeys(prompt.getQuestions().keySet());
		CreateDecisionRequest request = GoogleGenAiDecisionMapper.request(prompt, model, keys);

		if (logger.isTraceEnabled()) {
			logger.trace("GoogleGenAiDecisionModel call " + model + " with the following request: " + request);
		}

		// The observation sees the merged options, so the model name is always recorded.
		DecisionPrompt observedPrompt = prompt.mutate().options(options).build();
		var observationContext = DecisionModelObservationContext.builder()
			.decisionPrompt(observedPrompt)
			.provider(AiProvider.GOOGLE_GENAI_AI.value())
			.build();

		return Objects.requireNonNull(
				DecisionModelObservationDocumentation.DECISION_MODEL_OPERATION
					.observation(this.observationConvention, DEFAULT_OBSERVATION_CONVENTION, () -> observationContext,
							this.observationRegistry)
					.observe(() -> {
						DecisionResponse response = decide(prompt, keys, model, request);
						observationContext.setResponse(response);
						return response;
					}));
	}

	private DecisionResponse decide(DecisionPrompt prompt, Map<String, String> keys, String model,
			CreateDecisionRequest request) {
		CreateDecisionResponse response;
		try {
			// For Vertex AI, the SDK sends the location in place of the API version.
			// The base URL already has the version, so it must not be overridden.
			String apiVersion = this.genAiClient.vertexAI() ? null : this.connectionDetails.getApiVersion();
			response = this.genAiClient.decisions.create(apiVersion, request, null)
				.createDecisionResponse()
				.orElseThrow(() -> new IllegalStateException("The Gemini Decisions API returned no decision"));
		}
		catch (GaosApiException ex) {
			if (ex.code() < 400) {
				// Not an error of the API: the SDK could not read what it answered.
				throw new IllegalStateException(
						"The Gemini Decisions API returned a response that cannot be read: " + ex.getMessage(), ex);
			}
			String body = ex.bodyAsString().orElse(null);
			String blockReason = ex.code() == 400 ? GoogleGenAiDecisionMapper.blockReason(body) : null;
			if (blockReason != null) {
				// The request was blocked as a whole: every question is refused.
				if (logger.isDebugEnabled()) {
					logger.debug("The Gemini Decisions API blocked the request: " + blockReason);
				}
				return GoogleGenAiDecisionMapper.refused(prompt, model, blockReason);
			}
			// The exception of the SDK doesn't tell what the API answered, the body does.
			String message = ex.code() + " - " + (body != null ? body : ex.getMessage());
			if (isTransient(ex.code())) {
				throw new TransientAiException(message, ex);
			}
			throw new NonTransientAiException(message, ex);
		}
		catch (UncheckedIOException ex) {
			// The request did not get an answer: the connection failed or timed out.
			throw new TransientAiException("The request to the Gemini Decisions API failed: " + ex.getMessage(), ex);
		}
		catch (GenAiIOException ex) {
			// The request was not sent: the SDK could not refresh the credentials.
			String message = "The request to the Gemini Decisions API failed: " + ex.getMessage();
			if (ex.getCause() instanceof Retryable retryable && !retryable.isRetryable()) {
				throw new NonTransientAiException(message, ex);
			}
			throw new TransientAiException(message, ex);
		}
		return GoogleGenAiDecisionMapper.response(prompt, keys, model, response);
	}

	/**
	 * Whether a request that failed with the given HTTP status may succeed later: a
	 * timeout, a rate limit or a server error.
	 */
	private static boolean isTransient(int status) {
		return status == 408 || status == 429 || status >= 500;
	}

	public GoogleGenAiDecisionOptions getOptions() {
		return this.options;
	}

	public static final class Builder {

		private @Nullable GoogleGenAiDecisionConnectionDetails connectionDetails;

		private @Nullable GoogleGenAiDecisionOptions options;

		private @Nullable ObservationRegistry observationRegistry;

		private @Nullable DecisionModelObservationConvention observationConvention;

		private Builder() {
		}

		private Builder(GoogleGenAiDecisionModel model) {
			this.connectionDetails = model.connectionDetails;
			this.options = model.options;
			this.observationRegistry = model.observationRegistry;
			this.observationConvention = model.observationConvention;
		}

		/**
		 * The connection to the Gemini Developer API or to Vertex AI. It is required.
		 */
		public Builder connectionDetails(GoogleGenAiDecisionConnectionDetails connectionDetails) {
			this.connectionDetails = connectionDetails;
			return this;
		}

		/**
		 * The default options, which the options of a prompt override. The model defaults
		 * to {@link GoogleGenAiDecisionOptions#DEFAULT_MODEL}.
		 */
		public Builder options(@Nullable GoogleGenAiDecisionOptions options) {
			this.options = options;
			return this;
		}

		public Builder observationRegistry(@Nullable ObservationRegistry observationRegistry) {
			this.observationRegistry = observationRegistry;
			return this;
		}

		public Builder observationConvention(@Nullable DecisionModelObservationConvention observationConvention) {
			this.observationConvention = observationConvention;
			return this;
		}

		public GoogleGenAiDecisionModel build() {
			return new GoogleGenAiDecisionModel(this);
		}

	}

}
