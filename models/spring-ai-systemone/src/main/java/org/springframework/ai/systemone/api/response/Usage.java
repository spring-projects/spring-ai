/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.systemone.api.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.Nullable;

/**
 * Token consumption of one request. The state is processed once for the whole request, so
 * adding questions costs far less than issuing one call per question.
 *
 * @param inputTokens tokens consumed by the state and the questions
 * @param outputTokens tokens consumed producing the answers
 * @author Christian Tzolov
 * @since 2.1.0
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Usage(@JsonProperty("input_tokens") @Nullable Integer inputTokens,
		@JsonProperty("output_tokens") @Nullable Integer outputTokens) {

	/** A usage record with no counts reported. */
	public static final Usage EMPTY = new Usage(null, null);

	/**
	 * @return the sum of input and output tokens, counting an absent count as zero
	 */
	public int totalTokens() {
		return (this.inputTokens == null ? 0 : this.inputTokens) + (this.outputTokens == null ? 0 : this.outputTokens);
	}
}
