/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.qdrant.autoconfigure;

import org.junit.jupiter.api.Test;

import org.springframework.ai.vectorstore.qdrant.QdrantVectorStore;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author Christian Tzolov
 * @author Eddú Meléndez
 */
public class QdrantVectorStorePropertiesTests {

	@Test
	public void defaultValues() {
		var props = new QdrantVectorStoreProperties();

		assertThat(props.getCollectionName()).isEqualTo(QdrantVectorStore.DEFAULT_COLLECTION_NAME);
		assertThat(props.getContentFieldName()).isEqualTo(QdrantVectorStore.DEFAULT_CONTENT_FIELD_NAME);
		assertThat(props.getHost()).isEqualTo("localhost");
		assertThat(props.getPort()).isEqualTo(6334);
		assertThat(props.isUseTls()).isFalse();
		assertThat(props.getApiKey()).isNull();
		assertThat(props.getDimensions()).isNull();
	}

	@Test
	public void customValues() {
		var props = new QdrantVectorStoreProperties();

		props.setCollectionName("MY_COLLECTION");
		props.setContentFieldName("MY_CONTENT_FIELD");
		props.setHost("MY_HOST");
		props.setPort(999);
		props.setUseTls(true);
		props.setApiKey("MY_API_KEY");
		props.setDimensions(384);

		assertThat(props.getCollectionName()).isEqualTo("MY_COLLECTION");
		assertThat(props.getContentFieldName()).isEqualTo("MY_CONTENT_FIELD");
		assertThat(props.getHost()).isEqualTo("MY_HOST");
		assertThat(props.getPort()).isEqualTo(999);
		assertThat(props.isUseTls()).isTrue();
		assertThat(props.getApiKey()).isEqualTo("MY_API_KEY");
		assertThat(props.getDimensions()).isEqualTo(384);
	}

}
