/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.memory.repository.mongo;

import java.time.Instant;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import org.springframework.data.mongodb.core.mapping.Document;

/**
 * A record representing a conversation in MongoDB.
 *
 * @author Lukasz Jernas
 * @since 1.1.0
 */
@Document("ai_chat_memory")
public record Conversation(String conversationId, Message message, Instant timestamp) {
	public record Message(@Nullable String content, String type, Map<String, Object> metadata) {
	}
}
