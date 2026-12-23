/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.chat.memory.repository.mongo.autoconfigure;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@SuppressWarnings("removal")
public class MongoChatMemoryPropertiesTests {

	@Test
	void defaultValues_set() {
		var properties = new MongoChatMemoryProperties();
		assertThat(properties.getTtl()).isEqualTo(Duration.ZERO);
		assertThat(properties.isCreateIndices()).isFalse();
	}

	@Test
	void overrideValues() {
		var properties = new MongoChatMemoryProperties();
		properties.setTtl(Duration.ofMinutes(1));
		properties.setCreateIndices(true);

		assertThat(properties.getTtl()).isEqualTo(Duration.ofMinutes(1));
		assertThat(properties.isCreateIndices()).isTrue();
	}

}
