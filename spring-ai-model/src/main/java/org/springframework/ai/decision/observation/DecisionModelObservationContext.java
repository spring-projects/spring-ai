/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.decision.observation;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.decision.DecisionPrompt;
import org.springframework.ai.decision.DecisionResponse;
import org.springframework.ai.model.observation.ModelObservationContext;
import org.springframework.ai.observation.AiOperationMetadata;
import org.springframework.ai.observation.conventions.AiOperationType;
import org.springframework.util.Assert;

/**
 * Context used to store metadata for decision model exchanges.
 *
 * @author Thomas Vitale
 * @since 2.1.0
 */
public class DecisionModelObservationContext extends ModelObservationContext<DecisionPrompt, DecisionResponse> {

	DecisionModelObservationContext(DecisionPrompt decisionPrompt, String provider) {
		super(decisionPrompt,
				AiOperationMetadata.builder()
					.operationType(AiOperationType.DECISION.value())
					.provider(provider)
					.build());
	}

	public static Builder builder() {
		return new Builder();
	}

	public String getOperationType() {
		return AiOperationType.DECISION.value();
	}

	public static final class Builder {

		private @Nullable DecisionPrompt decisionPrompt;

		private @Nullable String provider;

		private Builder() {
		}

		public Builder decisionPrompt(DecisionPrompt decisionPrompt) {
			this.decisionPrompt = decisionPrompt;
			return this;
		}

		public Builder provider(String provider) {
			this.provider = provider;
			return this;
		}

		public DecisionModelObservationContext build() {
			Assert.notNull(this.decisionPrompt, "decisionPrompt cannot be null");
			Assert.hasText(this.provider, "provider cannot be null or empty");
			return new DecisionModelObservationContext(this.decisionPrompt, this.provider);
		}

	}

}
