/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.redis.autoconfigure;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author Julien Ruaux
 * @author Eddú Meléndez
 * @author Brian Sam-Bodden
 */
class RedisVectorStorePropertiesTests {

	@Test
	void defaultValues() {
		var props = new RedisVectorStoreProperties();
		assertThat(props.getIndexName()).isEqualTo("default-index");
		assertThat(props.getPrefix()).isEqualTo("default:");
		assertThat(props.getDimensions()).isNull();

		// Verify default HNSW parameters
		assertThat(props.getHnsw().getM()).isEqualTo(16);
		assertThat(props.getHnsw().getEfConstruction()).isEqualTo(200);
		assertThat(props.getHnsw().getEfRuntime()).isEqualTo(10);
	}

	@Test
	void customValues() {
		var props = new RedisVectorStoreProperties();
		props.setIndexName("myIdx");
		props.setPrefix("doc:");
		props.setDimensions(384);

		assertThat(props.getIndexName()).isEqualTo("myIdx");
		assertThat(props.getPrefix()).isEqualTo("doc:");
		assertThat(props.getDimensions()).isEqualTo(384);
	}

	@Test
	void customHnswValues() {
		var props = new RedisVectorStoreProperties();
		RedisVectorStoreProperties.HnswProperties hnsw = props.getHnsw();

		hnsw.setM(32);
		hnsw.setEfConstruction(100);
		hnsw.setEfRuntime(50);

		assertThat(props.getHnsw().getM()).isEqualTo(32);
		assertThat(props.getHnsw().getEfConstruction()).isEqualTo(100);
		assertThat(props.getHnsw().getEfRuntime()).isEqualTo(50);
	}

}
