/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.modern;

import io.modelcontextprotocol.modern.McpSchema.ClientCapabilities;
import io.modelcontextprotocol.modern.McpSchema.Resource;
import io.modelcontextprotocol.modern.server.feature.McpSyncResource;

import org.springframework.util.Assert;

/**
 * A listed resource together with the {@link McpSyncResource} that reads it. The SDK's
 * {@code McpSyncResource} carries no definition, because {@code resources/read} also
 * serves URIs that only match a template; a catalogue of static resources needs the
 * pairing.
 *
 * @param resource the definition returned by {@code resources/list}
 * @param handler the handler for {@code resources/read} of {@code resource.uri()}
 * @author Christian Tzolov
 * @since 2.1.0
 */
public record SyncResourceRegistration(Resource resource, McpSyncResource handler) {

	public SyncResourceRegistration {
		Assert.notNull(resource, "resource must not be null");
		Assert.notNull(handler, "handler must not be null");
	}

	/**
	 * Pairs a resource with a handler that requires no client capabilities.
	 * @since 2.1.0
	 */
	public static SyncResourceRegistration of(Resource resource, McpSyncResource.Handler handler) {
		return new SyncResourceRegistration(resource, McpSyncResource.of(handler));
	}

	/**
	 * Pairs a resource with a handler that only works with clients declaring
	 * {@code requiredCapabilities}. A read from any other client is rejected with
	 * {@code -32021} without running the handler.
	 * @since 2.1.0
	 */
	public static SyncResourceRegistration of(Resource resource, ClientCapabilities requiredCapabilities,
			McpSyncResource.Handler handler) {
		return new SyncResourceRegistration(resource, McpSyncResource.of(requiredCapabilities, handler));
	}

}
