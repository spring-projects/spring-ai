/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.postgresml.autoconfigure;

import org.springframework.ai.model.SpringAIModelProperties;
import org.springframework.ai.model.SpringAIModels;
import org.springframework.ai.postgresml.PostgresMlEmbeddingModel;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Auto-configuration class for PostgresMlEmbeddingModel.
 *
 * @author Utkarsh Srivastava
 * @author Christian Tzolov
 * @author Sebastien Deleuze
 */
@AutoConfiguration
@ConditionalOnClass(PostgresMlEmbeddingModel.class)
@ConditionalOnProperty(name = SpringAIModelProperties.EMBEDDING_MODEL, havingValue = SpringAIModels.POSTGRESML,
		matchIfMissing = true)
@EnableConfigurationProperties(PostgresMlEmbeddingProperties.class)
public class PostgresMlEmbeddingAutoConfiguration {

	@Bean
	@ConditionalOnMissingBean
	public PostgresMlEmbeddingModel postgresMlEmbeddingModel(JdbcTemplate jdbcTemplate,
			PostgresMlEmbeddingProperties embeddingProperties) {

		return new PostgresMlEmbeddingModel(jdbcTemplate, embeddingProperties.toOptions(),
				embeddingProperties.isCreateExtension());
	}

}
