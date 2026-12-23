/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.annotation.method.changed.prompt;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

import io.modelcontextprotocol.modern.McpSchema;
import reactor.core.publisher.Mono;

/**
 * A handler of the prompt list changes of the connections that speak the 2026-07-28
 * ("modern") MCP revision, the counterpart of
 * {@link AsyncPromptListChangedSpecification}.
 *
 * @param clients the names of the connections the handler hears about
 * @param promptListChangeHandler the handler, which takes the prompts in the modern
 * schema type
 * @author Christian Tzolov
 * @since 2.1.0
 */
public record AsyncModernPromptListChangedSpecification(String[] clients,
		Function<List<McpSchema.Prompt>, Mono<Void>> promptListChangeHandler) {

	public AsyncModernPromptListChangedSpecification {
		Objects.requireNonNull(clients, "clients must not be null");
		if (clients.length == 0 || Arrays.stream(clients).map(String::trim).anyMatch(String::isEmpty)) {
			throw new IllegalArgumentException("clients must not be empty");
		}
		Objects.requireNonNull(promptListChangeHandler, "promptListChangeHandler must not be null");
	}

}
