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

import javax.sql.DataSource;

import io.micrometer.observation.ObservationRegistry;

import org.springframework.ai.embedding.BatchingStrategy;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SpringAIVectorStoreTypes;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.db2.Db2VectorStore;
import org.springframework.ai.vectorstore.observation.VectorStoreObservationConvention;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Auto-configuration for the Db2 vector store.
 *
 * @since 2.1.1
 */
@AutoConfiguration
@ConditionalOnClass({ Db2VectorStore.class, DataSource.class, JdbcTemplate.class })
@EnableConfigurationProperties(Db2VectorStoreProperties.class)
@ConditionalOnProperty(name = SpringAIVectorStoreTypes.TYPE, havingValue = SpringAIVectorStoreTypes.DB2,
		matchIfMissing = true)
public class Db2VectorStoreAutoConfiguration {

	@Bean
	@ConditionalOnMissingBean(VectorStore.class)
	Db2VectorStore vectorStore(JdbcTemplate jdbcTemplate, EmbeddingModel embeddingModel,
			Db2VectorStoreProperties properties, ObjectProvider<ObservationRegistry> observationRegistry,
			ObjectProvider<VectorStoreObservationConvention> customObservationConvention,
			ObjectProvider<BatchingStrategy> batchingStrategy) {
		var builder = Db2VectorStore.builder(jdbcTemplate, embeddingModel)
			.tableName(properties.getTableName())
			.dimensions(properties.getDimensions())
			.initializeSchema(properties.isInitializeSchema())
			.approximateSearch(properties.isApproximateSearch())
			.observationRegistry(observationRegistry.getIfUnique(() -> ObservationRegistry.NOOP))
			.customObservationConvention(customObservationConvention.getIfAvailable());
		batchingStrategy.ifUnique(builder::batchingStrategy);
		return builder.build();
	}

}
