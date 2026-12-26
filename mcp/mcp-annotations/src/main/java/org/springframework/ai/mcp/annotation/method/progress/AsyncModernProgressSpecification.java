/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.annotation.method.progress;

import java.util.Arrays;
import java.util.Objects;
import java.util.function.BiFunction;

import io.modelcontextprotocol.modern.McpSchema.ProgressParams;
import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;

import org.springframework.ai.chat.model.ToolContext;

/**
 * A reactive progress handler for the connections that speak the 2026-07-28 ("modern")
 * MCP revision, the counterpart of {@link AsyncProgressSpecification}.
 *
 * @param clients the names of the connections the handler receives the progress of
 * @param progressHandler the handler, which takes the modern progress. Its second
 * argument is the tool context of the tool call that reports the progress, or
 * {@code null} if there is none
 * @author Christian Tzolov
 * @since 2.1.0
 */
public record AsyncModernProgressSpecification(String[] clients,
		BiFunction<ProgressParams, @Nullable ToolContext, Mono<Void>> progressHandler) {

	public AsyncModernProgressSpecification {
		Objects.requireNonNull(clients, "clients must not be null");
		if (clients.length == 0 || Arrays.stream(clients).map(String::trim).anyMatch(String::isEmpty)) {
			throw new IllegalArgumentException("At least one client Id must be specified");
		}
		Objects.requireNonNull(progressHandler, "progressHandler must not be null");
	}

}
