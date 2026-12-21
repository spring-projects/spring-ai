/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.chat.memory.repository.jdbc.autoconfigure;

import org.junit.jupiter.api.Test;

import org.springframework.boot.sql.init.DatabaseInitializationMode;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author Jonathan Leijendekker
 */
@SuppressWarnings("removal")
class JdbcChatMemoryRepositoryPropertiesTests {

	@Test
	void defaultValues() {
		var props = new JdbcChatMemoryRepositoryProperties();
		assertThat(props.getInitializeSchema()).isEqualTo(DatabaseInitializationMode.EMBEDDED);
	}

	@Test
	void customValues() {
		var props = new JdbcChatMemoryRepositoryProperties();
		props.setInitializeSchema(DatabaseInitializationMode.NEVER);
		assertThat(props.getInitializeSchema()).isEqualTo(DatabaseInitializationMode.NEVER);
	}

}
