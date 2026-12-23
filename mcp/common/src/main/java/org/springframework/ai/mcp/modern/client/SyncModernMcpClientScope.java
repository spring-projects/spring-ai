/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.modern.client;

import java.util.function.Supplier;

import io.modelcontextprotocol.modern.client.McpSyncClient;

/**
 * Decides which {@link McpSyncClient} of a connection serves a request, for an
 * application that wants neither a new client for each request nor one client for all of
 * them. A typical scope keeps one client for each user, so that the tool listing a server
 * marks as {@code private} is kept for that user for as long as the server allows:
 *
 * <pre class="code">
 * Map&lt;String, McpSyncClient&gt; clients = new ConcurrentHashMap&lt;&gt;();
 * SyncModernMcpClientScope perUser = (connection, clientFactory) -&gt; clients
 *     .computeIfAbsent(connection.name() + "/" + currentUserName(), key -&gt; clientFactory.get());
 * </pre>
 *
 * The scope is called once for each call to
 * {@link SyncModernMcpToolCallbackProvider#getToolCallbacks()}, on the thread that
 * resolves the tools, and the returned tool callbacks are bound to the client it returns.
 * It is not called for what the application does for itself, such as a listen stream: see
 * {@link SyncModernMcpConnection#applicationClient()}.
 * <p>
 * A scope that keeps clients decides how many it keeps and for how long. A client holds
 * no resource that must be released, so a client that is no longer needed is simply
 * dropped. A client that outlives a request must not hold a credential that expires: its
 * {@code transportContextProvider} should read the current credential of its user.
 *
 * @author Christian Tzolov
 * @since 2.1.0
 * @see SyncModernMcpConnection#scoped
 */
@FunctionalInterface
public interface SyncModernMcpClientScope {

	/**
	 * Returns the client that serves the current request of the given connection.
	 * @param connectionInfo the connection the request goes to
	 * @param clientFactory builds a new client for the connection on each call,
	 * configured as every client of that connection is
	 * @return the client, either one that the scope kept or a new one from the factory
	 */
	McpSyncClient client(McpModernConnectionInfo connectionInfo, Supplier<McpSyncClient> clientFactory);

}
