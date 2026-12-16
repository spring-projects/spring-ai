/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.weaviate.autoconfigure;

import org.springframework.boot.autoconfigure.service.connection.ConnectionDetails;

public interface WeaviateConnectionDetails extends ConnectionDetails {

	String getHost();

}
