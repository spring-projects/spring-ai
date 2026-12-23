/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.client;

import org.jspecify.annotations.Nullable;

/**
 * Represents a {@link org.springframework.ai.model.Model} response that includes the
 * entire response along with the specified response entity type.
 *
 * @param <R> the entire response type.
 * @param <E> the converted entity type.
 * @param response the entire response object.
 * @param entity the converted entity object.
 * @author Christian Tzolov
 * @author Thomas Vitale
 * @since 1.0.0
 */
public record ResponseEntity<R, E>(@Nullable R response, @Nullable E entity) {

	public @Nullable R getResponse() {
		return this.response;
	}

	public @Nullable E getEntity() {
		return this.entity;
	}

}
