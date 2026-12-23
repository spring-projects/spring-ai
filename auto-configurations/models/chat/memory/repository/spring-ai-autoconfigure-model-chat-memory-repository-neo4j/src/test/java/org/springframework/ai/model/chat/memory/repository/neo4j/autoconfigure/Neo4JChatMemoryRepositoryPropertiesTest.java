/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.chat.memory.repository.neo4j.autoconfigure;

import org.junit.jupiter.api.Test;

import org.springframework.ai.chat.memory.repository.neo4j.Neo4jChatMemoryRepositoryConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author Enrico Rampazzo
 * @since 1.0.0
 */
@SuppressWarnings("removal")
class Neo4JChatMemoryRepositoryPropertiesTest {

	@Test
	void defaultValues() {
		var props = new Neo4jChatMemoryRepositoryProperties();
		assertThat(props.getMediaLabel()).isEqualTo(Neo4jChatMemoryRepositoryConfig.DEFAULT_MEDIA_LABEL);
		assertThat(props.getMessageLabel()).isEqualTo(Neo4jChatMemoryRepositoryConfig.DEFAULT_MESSAGE_LABEL);
		assertThat(props.getMetadataLabel()).isEqualTo(Neo4jChatMemoryRepositoryConfig.DEFAULT_METADATA_LABEL);
		assertThat(props.getSessionLabel()).isEqualTo(Neo4jChatMemoryRepositoryConfig.DEFAULT_SESSION_LABEL);
		assertThat(props.getToolCallLabel()).isEqualTo(Neo4jChatMemoryRepositoryConfig.DEFAULT_TOOL_CALL_LABEL);
		assertThat(props.getToolResponseLabel()).isEqualTo(Neo4jChatMemoryRepositoryConfig.DEFAULT_TOOL_RESPONSE_LABEL);
	}

}
