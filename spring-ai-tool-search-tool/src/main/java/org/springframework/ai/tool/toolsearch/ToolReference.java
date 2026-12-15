/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.tool.toolsearch;

import java.util.Objects;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import org.jspecify.annotations.Nullable;

/**
 * Reference to a retrieved Tool with its name, relevance score, and summary.
 *
 * @author Christian Tzolov
 * @since 2.0.0
 */
@JsonInclude(JsonInclude.Include.NON_ABSENT)
@JsonIgnoreProperties(ignoreUnknown = true)
public record ToolReference(String toolName, @Nullable Double relevanceScore, String summary) {

	public static Builder builder() {
		return new Builder();
	}

	public static class Builder {

		@Nullable private String toolName;

		@Nullable private Double relevanceScore;

		@Nullable private String summary;

		public Builder toolName(String toolName) {
			this.toolName = toolName;
			return this;
		}

		public Builder relevanceScore(Double relevanceScore) {
			this.relevanceScore = relevanceScore;
			return this;
		}

		public Builder relevanceScore(Float relevanceScore) {
			this.relevanceScore = relevanceScore.doubleValue();
			return this;
		}

		public Builder summary(String summary) {
			this.summary = summary;
			return this;
		}

		public ToolReference build() {
			return new ToolReference(Objects.requireNonNull(this.toolName), this.relevanceScore,
					Objects.requireNonNull(this.summary));
		}

	}
}
