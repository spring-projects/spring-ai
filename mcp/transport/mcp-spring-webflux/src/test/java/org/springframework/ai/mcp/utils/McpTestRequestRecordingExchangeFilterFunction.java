/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.utils;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

import reactor.core.publisher.Mono;

import org.springframework.http.HttpMethod;
import org.springframework.web.reactive.function.server.HandlerFilterFunction;
import org.springframework.web.reactive.function.server.HandlerFunction;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;

/**
 * Simple {@link HandlerFilterFunction} which records calls made to an MCP server.
 *
 * @author Daniel Garnier-Moiroux
 * @author Yanming Zhou
 */
public class McpTestRequestRecordingExchangeFilterFunction implements HandlerFilterFunction {

	private final List<Call> calls = new CopyOnWriteArrayList<>();

	@Override
	public Mono<ServerResponse> filter(ServerRequest request, HandlerFunction next) {
		Map<String, String> headers = request.headers()
			.asHttpHeaders()
			.headerSet()
			.stream()
			.collect(Collectors.toMap(e -> e.getKey().toLowerCase(Locale.ROOT), e -> String.join(",", e.getValue())));

		var cr = request.bodyToMono(String.class).defaultIfEmpty("").map(body -> {
			this.calls.add(new Call(request.method(), headers, body));
			return ServerRequest.from(request).body(body).build();
		});

		return cr.flatMap(next::handle);

	}

	public List<Call> getCalls() {
		return List.copyOf(this.calls);
	}

	public record Call(HttpMethod method, Map<String, String> headers, String body) {

	}

}
