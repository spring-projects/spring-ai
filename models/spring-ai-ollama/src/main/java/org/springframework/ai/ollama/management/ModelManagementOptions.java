/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.ollama.management;

import java.time.Duration;
import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * Options for managing models in Ollama.
 *
 * @param pullModelStrategy the strategy to pull models
 * @param additionalModels additional models to manage
 * @param timeout the timeout for managing models
 * @param maxRetries the maximum number of retries
 * @author Thomas Vitale
 * @author Ilayaperumal Gopinathan
 * @since 1.0.0
 */
public record ModelManagementOptions(PullModelStrategy pullModelStrategy, @Nullable List<String> additionalModels,
		Duration timeout, Integer maxRetries) {

	public ModelManagementOptions {
		additionalModels = additionalModels != null ? List.copyOf(additionalModels) : List.of();
	}

	public static ModelManagementOptions defaults() {
		return new ModelManagementOptions(PullModelStrategy.NEVER, List.of(), Duration.ofMinutes(5), 0);
	}

	public static Builder builder() {
		return new Builder();
	}

	public static final class Builder {

		private PullModelStrategy pullModelStrategy = PullModelStrategy.NEVER;

		private List<String> additionalModels = List.of();

		private Duration timeout = Duration.ofMinutes(5);

		private Integer maxRetries = 0;

		public Builder pullModelStrategy(PullModelStrategy pullModelStrategy) {
			this.pullModelStrategy = pullModelStrategy;
			return this;
		}

		public Builder additionalModels(List<String> additionalModels) {
			this.additionalModels = additionalModels;
			return this;
		}

		public Builder timeout(Duration timeout) {
			this.timeout = timeout;
			return this;
		}

		public Builder maxRetries(Integer maxRetries) {
			this.maxRetries = maxRetries;
			return this;
		}

		public ModelManagementOptions build() {
			return new ModelManagementOptions(this.pullModelStrategy, this.additionalModels, this.timeout,
					this.maxRetries);
		}

	}

}
