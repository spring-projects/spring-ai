/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.systemone.api.response;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * The body of a {@code GET /v1/models} response.
 *
 * @param models the models available to the account
 * @author Christian Tzolov
 * @since 2.1.0
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ListModelsResponse(@JsonProperty("models") List<ModelMetadata> models) {

	public ListModelsResponse {
		models = models == null ? List.of() : List.copyOf(models);
	}
}
