/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.systemone.api.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import org.springframework.ai.systemone.api.question.Noul;

/**
 * The answer to a {@link Noul}: a single truth value between {@code 0} and {@code 1},
 * where {@code 1} means yes, {@code 0} means no and {@code 0.5} means undecided.
 *
 * <p>
 * Noul answers deliberately carry no confidence statistic; the value itself already
 * expresses how sure the model is, so it is thresholded directly.
 *
 * @param value the truth value, between {@code 0} and {@code 1}
 * @author Christian Tzolov
 * @since 2.1.0
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record NoulAnswer(@JsonProperty("noul") double value) implements Answer {

	@Override
	public AnswerType type() {
		return AnswerType.NOUL;
	}

	/**
	 * Tests the truth value against a threshold.
	 * @param threshold the inclusive lower bound above which the answer counts as yes
	 * @return {@code true} when {@code value >= threshold}
	 */
	public boolean isTrue(double threshold) {
		return this.value >= threshold;
	}

	/**
	 * Tests the truth value against {@code 0.5}, inclusive like {@link #isTrue(double)},
	 * so an undecided answer counts as yes. Pass a higher threshold to ask for more than
	 * that.
	 * @return {@code true} when the truth value is at least {@code 0.5}
	 */
	public boolean isTrue() {
		return isTrue(0.5d);
	}
}
