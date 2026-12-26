/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.milvus.autoconfigure;

import org.springframework.boot.autoconfigure.service.connection.ConnectionDetails;

/**
 * Connection details for a Milvus service client.
 *
 * @author Eddú Meléndez
 */
public interface MilvusServiceClientConnectionDetails extends ConnectionDetails {

	String getHost();

	int getPort();

}
