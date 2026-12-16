/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.ollama.autoconfigure;

import org.springframework.boot.autoconfigure.service.connection.ConnectionDetails;

/**
 * Connection details for an Ollama service.
 *
 * @author Eddú Meléndez
 */
public interface OllamaConnectionDetails extends ConnectionDetails {

	String getBaseUrl();

}
