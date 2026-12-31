/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.google.genai.decision;

import java.time.Duration;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.genai.Client;
import com.google.genai.types.HttpOptions;
import org.jspecify.annotations.Nullable;

import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

/**
 * The connection a {@link GoogleGenAiDecisionModel} uses: a Google GenAI {@link Client}
 * for the Gemini Developer API, built from an API key, or for Vertex AI, built from a
 * Google Cloud project and its credentials. A client can also be given as it is.
 *
 * <p>
 * For the Gemini Developer API, the details also name the version of the API the
 * decisions are requested from, {@link #DEFAULT_API_VERSION} unless another one is set.
 * It applies to the decision requests whatever version the client defaults to, since the
 * SDK client defaults to {@code v1}, which doesn't serve the Decisions API. For Vertex
 * AI, the decisions are requested from the version the client is configured with.
 *
 * <p>
 * A client built by these details gives each attempt of a request a timeout,
 * {@link #DEFAULT_TIMEOUT} unless another one is set, since the SDK client sets none and
 * would wait forever for an answer that doesn't come.
 *
 * @author Christian Tzolov
 * @since 2.1.1
 */
public final class GoogleGenAiDecisionConnectionDetails {

	/**
	 * The version of the Gemini Developer API that serves the Decisions API.
	 */
	public static final String DEFAULT_API_VERSION = "v1beta";

	/**
	 * The Google Cloud location the decisions are requested from, for Vertex AI.
	 * @since 2.1.2
	 */
	public static final String DEFAULT_LOCATION = "global";

	/**
	 * The timeout of each attempt of a request, for a client built by these details.
	 */
	public static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(120);

	private static final String CLOUD_PLATFORM_SCOPE = "https://www.googleapis.com/auth/cloud-platform";

	private final Client genAiClient;

	private final String apiVersion;

	private GoogleGenAiDecisionConnectionDetails(Client genAiClient, String apiVersion) {
		this.genAiClient = genAiClient;
		this.apiVersion = apiVersion;
	}

	public static Builder builder() {
		return new Builder();
	}

	public Client getGenAiClient() {
		return this.genAiClient;
	}

	/**
	 * The version of the Gemini Developer API the decisions are requested from. It is not
	 * used for Vertex AI, whose requests use the version the client is configured with.
	 */
	public String getApiVersion() {
		return this.apiVersion;
	}

	public static final class Builder {

		private @Nullable String apiKey;

		private @Nullable String projectId;

		private @Nullable String location;

		private @Nullable GoogleCredentials credentials;

		private @Nullable Client genAiClient;

		private @Nullable String apiVersion;

		private @Nullable Duration timeout;

		private Builder() {
		}

		/**
		 * The API key of the Gemini Developer API. It takes precedence over the Vertex AI
		 * settings.
		 */
		public Builder apiKey(@Nullable String apiKey) {
			this.apiKey = apiKey;
			return this;
		}

		/**
		 * Sets the Google Cloud project ID (Vertex AI mode).
		 * @param projectId the Google Cloud project ID
		 * @return this builder
		 * @since 2.1.2
		 */
		public Builder projectId(@Nullable String projectId) {
			this.projectId = projectId;
			return this;
		}

		/**
		 * Sets the Google Cloud location (Vertex AI mode). Defaults to
		 * {@link #DEFAULT_LOCATION} when unset. The Decisions API is served by the
		 * {@code global}, {@code us} and {@code eu} locations, not by single regions.
		 * @param location the Google Cloud location
		 * @return this builder
		 * @since 2.1.2
		 */
		public Builder location(@Nullable String location) {
			this.location = location;
			return this;
		}

		/**
		 * Sets the Google credentials (Vertex AI mode). Application Default Credentials
		 * are used when unset. Credentials that need a scope and have none, such as the
		 * ones read from a service account key, get the {@code cloud-platform} one.
		 * @param credentials the Google credentials
		 * @return this builder
		 * @since 2.1.2
		 */
		public Builder credentials(@Nullable GoogleCredentials credentials) {
			this.credentials = credentials;
			return this;
		}

		/**
		 * A custom {@link Client}, in which case the other settings are ignored, except
		 * for the API version when the client is for the Gemini Developer API.
		 */
		public Builder client(@Nullable Client genAiClient) {
			this.genAiClient = genAiClient;
			return this;
		}

		/**
		 * The version of the API to request the decisions from. Defaults to
		 * {@link #DEFAULT_API_VERSION} for the Gemini Developer API. For Vertex AI, this
		 * configures the client being built; a custom client keeps its own version.
		 */
		public Builder apiVersion(@Nullable String apiVersion) {
			this.apiVersion = apiVersion;
			return this;
		}

		/**
		 * The timeout of each attempt of a request, for the client built by these
		 * details. Defaults to {@link #DEFAULT_TIMEOUT}.
		 */
		public Builder timeout(@Nullable Duration timeout) {
			this.timeout = timeout;
			return this;
		}

		public GoogleGenAiDecisionConnectionDetails build() {
			String apiVersion = StringUtils.hasText(this.apiVersion) ? this.apiVersion : DEFAULT_API_VERSION;
			if (this.genAiClient != null) {
				return new GoogleGenAiDecisionConnectionDetails(this.genAiClient, apiVersion);
			}
			Duration timeout = this.timeout != null ? this.timeout : DEFAULT_TIMEOUT;
			Assert.isTrue(!timeout.isNegative() && !timeout.isZero(), "timeout must be positive");
			HttpOptions.Builder httpOptions = HttpOptions.builder().timeout(Math.toIntExact(timeout.toMillis()));
			Client.Builder clientBuilder = Client.builder();
			if (StringUtils.hasText(this.apiKey)) {
				clientBuilder.apiKey(this.apiKey).vertexAI(false);
			}
			else {
				Assert.hasText(this.projectId,
						"Either an API key (Gemini Developer API) or a project ID (Vertex AI) must be provided");
				clientBuilder.project(this.projectId)
					.location(StringUtils.hasText(this.location) ? this.location : DEFAULT_LOCATION)
					.vertexAI(true);
				if (this.credentials != null) {
					// The SDK scopes the default credentials only, not the given ones.
					clientBuilder.credentials(this.credentials.createScopedRequired()
							? this.credentials.createScoped(CLOUD_PLATFORM_SCOPE) : this.credentials);
				}
				if (StringUtils.hasText(this.apiVersion)) {
					httpOptions.apiVersion(this.apiVersion);
				}
			}
			Client client = clientBuilder.httpOptions(httpOptions.build()).build();
			return new GoogleGenAiDecisionConnectionDetails(client, apiVersion);
		}

	}

}
