/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.client.advisor;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ChatModelCallAdvisor}.
 *
 * @author Thomas Vitale
 */
class ChatModelCallAdvisorTests {

	@Test
	void whenChatModelIsNullThenThrow() {
		assertThatThrownBy(() -> ChatModelCallAdvisor.builder().chatModel(null).build())
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("chatModel cannot be null");
	}

}
