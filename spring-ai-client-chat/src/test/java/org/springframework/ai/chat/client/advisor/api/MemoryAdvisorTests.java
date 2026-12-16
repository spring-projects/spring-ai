/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.client.advisor.api;

import org.junit.jupiter.api.Test;

import org.springframework.ai.chat.memory.ChatMemory;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@link MemoryAdvisor}.
 *
 * @author Christian Tzolov
 */
@SuppressWarnings("removal")
class MemoryAdvisorTests {

	@Test
	void conversationIdKeyIsTheOneChatMemoryUses() {
		// Both keys must stay the same text, so a request carrying either one reaches
		// every memory advisor, the ChatMemory-based ones included
		assertThat(MemoryAdvisor.CONVERSATION_ID).isEqualTo(ChatMemory.CONVERSATION_ID)
			.isEqualTo("chat_memory_conversation_id");
	}

}
