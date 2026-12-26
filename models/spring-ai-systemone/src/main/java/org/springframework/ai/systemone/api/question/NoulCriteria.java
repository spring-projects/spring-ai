/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.systemone.api.question;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.Nullable;

import org.springframework.ai.systemone.api.JsonContent;

/**
 * Optional descriptions of the two sides of a {@link Noul}. Supplying them pins down a
 * subtle yes/no boundary that the instructions alone leave ambiguous.
 *
 * @param whenTrue what the yes outcome means, or {@code null} to leave it undescribed
 * @param whenFalse what the no outcome means, or {@code null} to leave it undescribed
 * @author Christian Tzolov
 * @since 2.1.0
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record NoulCriteria(@JsonProperty("true") @Nullable JsonContent whenTrue,
		@JsonProperty("false") @Nullable JsonContent whenFalse) {
}
