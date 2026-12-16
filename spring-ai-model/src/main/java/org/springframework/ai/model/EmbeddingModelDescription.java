/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model;

/**
 * Description of an embedding model.
 *
 * @author Christian Tzolov
 */
public interface EmbeddingModelDescription extends ModelDescription {

	default int getDimensions() {
		return -1;
	}

}
