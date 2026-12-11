/*
 * Copyright 2023-present the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.springframework.ai.vectorstore.db2.autoconfigure;

import org.junit.jupiter.api.Test;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.db2.Db2VectorStore;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class Db2VectorStoreAutoConfigurationTests {

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withConfiguration(AutoConfigurations.of(Db2VectorStoreAutoConfiguration.class))
		.withBean(JdbcTemplate.class, () -> mock(JdbcTemplate.class))
		.withBean(EmbeddingModel.class, () -> mock(EmbeddingModel.class));

	@Test
	void createsStoreAndBindsProperties() {
		this.contextRunner
			.withPropertyValues("spring.ai.vectorstore.type=db2", "spring.ai.vectorstore.db2.table-name=APP.DOCUMENTS",
					"spring.ai.vectorstore.db2.dimensions=3", "spring.ai.vectorstore.db2.approximate-search=true")
			.run(context -> {
				assertThat(context).hasSingleBean(Db2VectorStore.class);
				var properties = context.getBean(Db2VectorStoreProperties.class);
				assertThat(properties.getTableName()).isEqualTo("APP.DOCUMENTS");
				assertThat(properties.getDimensions()).isEqualTo(3);
				assertThat(properties.isApproximateSearch()).isTrue();
				assertThat(properties.isInitializeSchema()).isFalse();
			});
	}

	@Test
	void backsOffWhenAnotherStoreIsSelected() {
		this.contextRunner.withPropertyValues("spring.ai.vectorstore.type=pgvector")
			.run(context -> assertThat(context).doesNotHaveBean(Db2VectorStore.class));
	}

	@Test
	void backsOffForUserDefinedStore() {
		this.contextRunner.withBean(VectorStore.class, () -> mock(VectorStore.class))
			.run(context -> assertThat(context).doesNotHaveBean(Db2VectorStore.class));
	}

}
