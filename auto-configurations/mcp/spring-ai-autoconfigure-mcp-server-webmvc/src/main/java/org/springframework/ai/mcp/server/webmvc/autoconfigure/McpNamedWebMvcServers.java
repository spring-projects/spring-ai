/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.server.webmvc.autoconfigure;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import io.modelcontextprotocol.server.McpSyncServer;

import org.springframework.util.Assert;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.ServerResponse;

/**
 * The named MCP servers of an application, each on its own Streamable-HTTP endpoint.
 *
 * @since 2.1.2
 */
public final class McpNamedWebMvcServers implements AutoCloseable {

	private final Map<String, McpSyncServer> servers;

	private final RouterFunction<ServerResponse> routerFunction;

	McpNamedWebMvcServers(Map<String, McpSyncServer> servers, List<RouterFunction<ServerResponse>> routerFunctions) {
		Assert.notEmpty(servers, "Servers must not be empty");
		this.servers = new LinkedHashMap<>(servers);
		this.routerFunction = routerFunctions.stream().reduce(RouterFunction::and).orElseThrow();
	}

	/**
	 * Returns the server with the given name.
	 * @param name the name of the server in the configuration
	 * @return the server
	 * @throws IllegalArgumentException if there is no server with this name
	 */
	public McpSyncServer getServer(String name) {
		McpSyncServer server = this.servers.get(name);
		if (server == null) {
			throw new IllegalArgumentException("No MCP server named '" + name + "'");
		}
		return server;
	}

	RouterFunction<ServerResponse> getRouterFunction() {
		return this.routerFunction;
	}

	@Override
	public void close() {
		this.servers.values().forEach(McpSyncServer::close);
	}

}
