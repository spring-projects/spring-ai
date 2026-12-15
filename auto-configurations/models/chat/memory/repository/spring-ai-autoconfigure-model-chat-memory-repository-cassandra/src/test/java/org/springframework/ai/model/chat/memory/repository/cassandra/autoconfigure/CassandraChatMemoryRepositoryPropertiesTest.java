/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.chat.memory.repository.cassandra.autoconfigure;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import org.springframework.ai.chat.memory.repository.cassandra.CassandraChatMemoryRepositoryConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author Mick Semb Wever
 * @author Jihoon Kim
 * @since 1.0.0
 */
@SuppressWarnings("removal")
class CassandraChatMemoryRepositoryPropertiesTest {

	@Test
	void defaultValues() {
		var props = new CassandraChatMemoryRepositoryProperties();
		assertThat(props.getKeyspace()).isEqualTo(CassandraChatMemoryRepositoryConfig.DEFAULT_KEYSPACE_NAME);
		assertThat(props.getTable()).isEqualTo(CassandraChatMemoryRepositoryConfig.DEFAULT_TABLE_NAME);
		assertThat(props.getMessagesColumn())
			.isEqualTo(CassandraChatMemoryRepositoryConfig.DEFAULT_MESSAGES_COLUMN_NAME);

		assertThat(props.getTimeToLive()).isNull();
		assertThat(props.isInitializeSchema()).isTrue();
	}

	@Test
	void customValues() {
		var props = new CassandraChatMemoryRepositoryProperties();
		props.setKeyspace("my_keyspace");
		props.setTable("my_table");
		props.setMessagesColumn("my_messages_column");
		props.setTimeToLive(Duration.ofDays(1));
		props.setInitializeSchema(false);

		assertThat(props.getKeyspace()).isEqualTo("my_keyspace");
		assertThat(props.getTable()).isEqualTo("my_table");
		assertThat(props.getMessagesColumn()).isEqualTo("my_messages_column");
		assertThat(props.getTimeToLive()).isEqualTo(Duration.ofDays(1));
		assertThat(props.isInitializeSchema()).isFalse();
	}

}
