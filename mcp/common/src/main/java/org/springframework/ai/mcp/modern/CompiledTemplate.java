/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.modern;

import io.modelcontextprotocol.util.McpUriTemplateManager;
import io.modelcontextprotocol.util.McpUriTemplateManagerFactory;

/**
 * A resource template registration with its URI template compiled for matching
 * {@code resources/read} URIs. Compiled eagerly so that an invalid template fails at
 * registration time.
 *
 * @param <R> the registration type, sync or async
 * @author Christian Tzolov
 */
record CompiledTemplate<R>(R registration, McpUriTemplateManager matcher) {

	static <R> CompiledTemplate<R> compile(R registration, String uriTemplate, McpUriTemplateManagerFactory factory) {
		return new CompiledTemplate<>(registration, factory.create(uriTemplate));
	}

	boolean matches(String uri) {
		return this.matcher.matches(uri);
	}

}
