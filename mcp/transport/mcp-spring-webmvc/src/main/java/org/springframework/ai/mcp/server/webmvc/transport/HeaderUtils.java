/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.server.webmvc.transport;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.web.servlet.function.ServerRequest;

/**
 * Utility class for working with HTTP headers. Internal use only.
 *
 * @author Daniel Garnier-Moiroux
 * @author Yanming Zhou
 */
final class HeaderUtils {

	private HeaderUtils() {
	}

	static Map<String, List<String>> collectHeaders(ServerRequest request) {
		return request.headers()
			.asHttpHeaders()
			.headerSet()
			.stream()
			.collect(Collectors.toUnmodifiableMap(e -> e.getKey().toLowerCase(Locale.ROOT), Map.Entry::getValue));
	}

}
