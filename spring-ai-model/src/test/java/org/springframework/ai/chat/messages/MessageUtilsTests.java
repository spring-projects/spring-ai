/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.messages;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import org.springframework.core.io.ClassPathResource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link MessageUtils}.
 *
 * @author Thomas Vitale
 */
class MessageUtilsTests {

	@Test
	void readResource() {
		String content = MessageUtils.readResource(new ClassPathResource("prompt-user.txt"));
		assertThat(content).isEqualTo("Hello, world!");
	}

	@Test
	void readResourceWhenNull() {
		assertThatThrownBy(() -> MessageUtils.readResource(null)).isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("resource cannot be null");
	}

	@Test
	void readResourceWithCharset() {
		String content = MessageUtils.readResource(new ClassPathResource("prompt-user.txt"), StandardCharsets.UTF_8);
		assertThat(content).isEqualTo("Hello, world!");
	}

	@Test
	void readResourceWithCharsetWhenNull() {
		assertThatThrownBy(() -> MessageUtils.readResource(new ClassPathResource("prompt-user.txt"), null))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("charset cannot be null");
	}

	@Test
	void readResourceWithCharsetWhenResourceNull() {
		assertThatThrownBy(() -> MessageUtils.readResource(null, StandardCharsets.UTF_8))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("resource cannot be null");
	}

}
