/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.minimization;

import org.springframework.util.Assert;

/**
 * A span of sensitive text found by a {@link SensitiveDataDetector}.
 *
 * @param start inclusive start index in the original text
 * @param end exclusive end index in the original text
 * @param category detector-defined category, for example {@code email}
 * @param value the matched substring
 * @author Lordwill Kandiro
 * @since 2.1.2
 */
public record SensitiveDataMatch(int start, int end, String category, String value) {

	public SensitiveDataMatch {
		Assert.isTrue(start >= 0 && end >= start, "Invalid match range: start=" + start + ", end=" + end);
		Assert.hasText(category, "category must not be blank");
		Assert.notNull(value, "value must not be null");
	}

	/**
	 * Describes the span without the matched text, so logging a match does not leak it.
	 */
	@Override
	public String toString() {
		return "SensitiveDataMatch[start=" + this.start + ", end=" + this.end + ", category=" + this.category + "]";
	}

}
