/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.pgvector.autoconfigure;

import org.junit.jupiter.api.Test;

import org.springframework.ai.vectorstore.pgvector.PgVectorStore;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore.PgDistanceType;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore.PgIndexType;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author Christian Tzolov
 */
public class PgVectorStorePropertiesTests {

	@Test
	public void defaultValues() {
		var props = new PgVectorStoreProperties();
		assertThat(props.getDimensions()).isEqualTo(PgVectorStore.INVALID_EMBEDDING_DIMENSION);
		assertThat(props.getDistanceType()).isEqualTo(PgDistanceType.COSINE_DISTANCE);
		assertThat(props.getIndexType()).isEqualTo(PgIndexType.HNSW);
		assertThat(props.isRemoveExistingVectorStoreTable()).isFalse();

		assertThat(props.isSchemaValidation()).isFalse();
		assertThat(props.getSchemaName()).isEqualTo(PgVectorStore.DEFAULT_SCHEMA_NAME);
		assertThat(props.getTableName()).isEqualTo(PgVectorStore.DEFAULT_TABLE_NAME);

		assertThat(props.getContentFieldName()).isEqualTo(PgVectorStore.DEFAULT_CONTENT_FIELD_NAME);
		assertThat(props.getMetadataFieldName()).isEqualTo(PgVectorStore.DEFAULT_METADATA_FIELD_NAME);
		assertThat(props.getEmbeddingFieldName()).isEqualTo(PgVectorStore.DEFAULT_EMBEDDING_FIELD_NAME);
	}

	@Test
	public void customValues() {
		var props = new PgVectorStoreProperties();

		props.setDimensions(1536);
		props.setDistanceType(PgDistanceType.EUCLIDEAN_DISTANCE);
		props.setIndexType(PgIndexType.IVFFLAT);
		props.setRemoveExistingVectorStoreTable(true);

		props.setSchemaValidation(true);
		props.setSchemaName("my_vector_schema");
		props.setTableName("my_vector_table");

		props.setContentFieldName("body");
		props.setMetadataFieldName("meta");
		props.setEmbeddingFieldName("vec");

		assertThat(props.getDimensions()).isEqualTo(1536);
		assertThat(props.getDistanceType()).isEqualTo(PgDistanceType.EUCLIDEAN_DISTANCE);
		assertThat(props.getIndexType()).isEqualTo(PgIndexType.IVFFLAT);
		assertThat(props.isRemoveExistingVectorStoreTable()).isTrue();

		assertThat(props.isSchemaValidation()).isTrue();
		assertThat(props.getSchemaName()).isEqualTo("my_vector_schema");
		assertThat(props.getTableName()).isEqualTo("my_vector_table");

		assertThat(props.getContentFieldName()).isEqualTo("body");
		assertThat(props.getMetadataFieldName()).isEqualTo("meta");
		assertThat(props.getEmbeddingFieldName()).isEqualTo("vec");
	}

}
