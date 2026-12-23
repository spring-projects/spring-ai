/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.annotation.method.changed.resource;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

import io.modelcontextprotocol.modern.McpSchema;
import reactor.core.publisher.Mono;

/**
 * A handler of the resource list changes of the connections that speak the 2026-07-28
 * ("modern") MCP revision, the counterpart of
 * {@link AsyncResourceListChangedSpecification}.
 *
 * @param clients the names of the connections the handler hears about
 * @param resourceListChangeHandler the handler, which takes the resources in the modern
 * schema type
 * @author Christian Tzolov
 * @since 2.1.0
 */
public record AsyncModernResourceListChangedSpecification(String[] clients,
		Function<List<McpSchema.Resource>, Mono<Void>> resourceListChangeHandler) {

	public AsyncModernResourceListChangedSpecification {
		Objects.requireNonNull(clients, "clients must not be null");
		if (clients.length == 0 || Arrays.stream(clients).map(String::trim).anyMatch(String::isEmpty)) {
			throw new IllegalArgumentException("clients must not be empty");
		}
		Objects.requireNonNull(resourceListChangeHandler, "resourceListChangeHandler must not be null");
	}

}
