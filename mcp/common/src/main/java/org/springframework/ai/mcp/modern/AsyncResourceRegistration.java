/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.modern;

import io.modelcontextprotocol.modern.McpSchema.ClientCapabilities;
import io.modelcontextprotocol.modern.McpSchema.Resource;
import io.modelcontextprotocol.modern.server.feature.McpAsyncResource;

import org.springframework.util.Assert;

/**
 * The asynchronous twin of {@link SyncResourceRegistration}: a listed resource together
 * with the {@link McpAsyncResource} that reads it.
 *
 * @param resource the definition returned by {@code resources/list}
 * @param handler the handler for {@code resources/read} of {@code resource.uri()}
 * @author Christian Tzolov
 * @since 2.1.0
 */
public record AsyncResourceRegistration(Resource resource, McpAsyncResource handler) {

	public AsyncResourceRegistration {
		Assert.notNull(resource, "resource must not be null");
		Assert.notNull(handler, "handler must not be null");
	}

	/**
	 * Pairs a resource with a handler that requires no client capabilities.
	 * @since 2.1.0
	 */
	public static AsyncResourceRegistration of(Resource resource, McpAsyncResource.Handler handler) {
		return new AsyncResourceRegistration(resource, McpAsyncResource.of(handler));
	}

	/**
	 * Pairs a resource with a handler that only works with clients declaring
	 * {@code requiredCapabilities}. A read from any other client is rejected with
	 * {@code -32021} without running the handler.
	 * @since 2.1.0
	 */
	public static AsyncResourceRegistration of(Resource resource, ClientCapabilities requiredCapabilities,
			McpAsyncResource.Handler handler) {
		return new AsyncResourceRegistration(resource, McpAsyncResource.of(requiredCapabilities, handler));
	}

}
