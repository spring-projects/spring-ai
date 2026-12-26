/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.embedding;

import org.springframework.ai.model.Model;

/**
 * EmbeddingModel is a generic interface for embedding models.
 *
 * @author Christian Tzolov
 * @since 1.0.0
 */
public interface DocumentEmbeddingModel extends Model<DocumentEmbeddingRequest, EmbeddingResponse> {

	@Override
	EmbeddingResponse call(DocumentEmbeddingRequest request);

	int dimensions();

}
