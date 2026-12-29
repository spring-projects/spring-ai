/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.server.common.autoconfigure.properties;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.Assert;

/**
 * Configuration properties for the Model Context Protocol (MCP) server.
 * <p>
 * These properties control the behavior and configuration of the MCP server, including:
 * <ul>
 * <li>Server identification (name and version)</li>
 * <li>Change notification settings for tools, resources, and prompts</li>
 * <li>Web transport endpoint configuration</li>
 * </ul>
 * <p>
 * All properties are prefixed with {@code spring.ai.mcp.server}.
 *
 * @author Christian Tzolov
 * @since 1.0.0
 * @see org.springframework.ai.mcp.server.common.autoconfigure.McpServerAutoConfiguration
 * @see org.springframework.ai.mcp.server.common.autoconfigure.McpServerStatelessAutoConfiguration
 * @see org.springframework.ai.mcp.server.common.autoconfigure.StatelessToolCallbackConverterAutoConfiguration
 * @see org.springframework.ai.mcp.server.common.autoconfigure.ToolCallbackConverterAutoConfiguration
 */
@ConfigurationProperties(McpServerProperties.CONFIG_PREFIX)
public class McpServerProperties {

	public static final String CONFIG_PREFIX = "spring.ai.mcp.server";

	/**
	 * Enable/disable the MCP server.
	 * <p>
	 * When set to false, the MCP server and all its components will not be initialized.
	 */
	private boolean enabled = true;

	/**
	 * Enable/disable the standard input/output (stdio) transport.
	 * <p>
	 * When enabled, the server will listen for incoming messages on the standard input
	 * and write responses to the standard output.
	 */
	private boolean stdio = false;

	/**
	 * The name of the MCP server instance.
	 * <p>
	 * This name is used to identify the server in logs and monitoring.
	 */
	private String name = "mcp-server";

	/**
	 * The version of the MCP server instance.
	 */
	private String version = "1.0.0";

	/**
	 * The instructions of the MCP server instance.
	 * <p>
	 * These instructions are used to provide guidance to the client on how to interact
	 * with this server.
	 */
	private @Nullable String instructions = null;

	/**
	 * The type of server to use for MCP server communication.
	 * <p>
	 * Supported types are:
	 * <ul>
	 * <li>SYNC - Standard synchronous server (default)</li>
	 * <li>ASYNC - Asynchronous server</li>
	 * </ul>
	 */
	private ApiType type = ApiType.SYNC;

	private final Capabilities capabilities = new Capabilities();

	private ServerProtocol protocol = ServerProtocol.STREAMABLE;

	/**
	 * Whether to re-expose downstream MCP tools (provided by MCP clients) as tools in
	 * this MCP server. Defaults to false.
	 */
	private boolean exposeMcpClientTools = false;

	/**
	 * Sets the duration to wait for server responses before timing out requests. This
	 * timeout applies to all requests made through the client, including tool calls,
	 * resource access, and prompt operations.
	 */
	private Duration requestTimeout = Duration.ofSeconds(20);

	public Duration getRequestTimeout() {
		return this.requestTimeout;
	}

	public boolean isExposeMcpClientTools() {
		return this.exposeMcpClientTools;
	}

	public void setExposeMcpClientTools(boolean exposeMcpClientTools) {
		this.exposeMcpClientTools = exposeMcpClientTools;
	}

	public void setRequestTimeout(Duration requestTimeout) {
		Assert.notNull(requestTimeout, "Request timeout must not be null");
		this.requestTimeout = requestTimeout;
	}

	public Capabilities getCapabilities() {
		return this.capabilities;
	}

	public enum ServerProtocol {

		/**
		 * Legacy HTTP+SSE transport (2024-11-05 revision).
		 */
		SSE,
		/**
		 * Streamable-HTTP transport with sessions (2025-03-26 revision and later).
		 */
		STREAMABLE,
		/**
		 * Session-less Streamable-HTTP transport.
		 */
		STATELESS,
		/**
		 * The 2026-07-28 specification revision: stateless, {@code server/discover}
		 * based, multi round-trip requests, no sessions.
		 */
		MODERN

	}

	/**
	 * API types supported by the MCP server.
	 */
	public enum ApiType {

		/**
		 * Synchronous (McpSyncServer) server
		 */
		SYNC,

		/**
		 * Asynchronous (McpAsyncServer) server
		 */
		ASYNC

	}

	/**
	 * (Optional) response MIME type per tool name.
	 */
	private final Map<String, String> toolResponseMimeType = new HashMap<>();

	/**
	 * Named MCP servers, each with its own endpoint and its own selection of tools. When
	 * empty, a single server exposes all the tools.
	 */
	private final Map<String, NamedServer> servers = new LinkedHashMap<>();

	/**
	 * Whether to keep the single server that exposes all the tools when named servers are
	 * configured. Has no effect without named servers.
	 */
	private boolean defaultServerEnabled = false;

	public boolean isStdio() {
		return this.stdio;
	}

	public void setStdio(boolean stdio) {
		this.stdio = stdio;
	}

	public boolean isEnabled() {
		return this.enabled;
	}

	public void setEnabled(boolean enabled) {
		this.enabled = enabled;
	}

	public String getName() {
		return this.name;
	}

	public void setName(String name) {
		Assert.hasText(name, "Name must not be empty");
		this.name = name;
	}

	public String getVersion() {
		return this.version;
	}

	public void setVersion(String version) {
		Assert.hasText(version, "Version must not be empty");
		this.version = version;
	}

	public @Nullable String getInstructions() {
		return this.instructions;
	}

	public void setInstructions(@Nullable String instructions) {
		this.instructions = instructions;
	}

	public ApiType getType() {
		return this.type;
	}

	public void setType(ApiType serverType) {
		Assert.notNull(serverType, "Server type must not be null");
		this.type = serverType;
	}

	public Map<String, String> getToolResponseMimeType() {
		return this.toolResponseMimeType;
	}

	public Map<String, NamedServer> getServers() {
		return this.servers;
	}

	public boolean isDefaultServerEnabled() {
		return this.defaultServerEnabled;
	}

	public void setDefaultServerEnabled(boolean defaultServerEnabled) {
		this.defaultServerEnabled = defaultServerEnabled;
	}

	public ServerProtocol getProtocol() {
		return this.protocol;
	}

	public void setProtocol(ServerProtocol serverMode) {
		Assert.notNull(serverMode, "Server mode must not be null");
		this.protocol = serverMode;
	}

	/**
	 * A named MCP server.
	 *
	 * @since 2.1.2
	 */
	public static class NamedServer {

		/**
		 * The endpoint path of the server. Defaults to the MCP endpoint followed by the
		 * name of the server.
		 */
		private @Nullable String endpoint;

		/**
		 * The instructions of the server. Defaults to the instructions of the MCP server.
		 */
		private @Nullable String instructions;

		/**
		 * The names of the tools that the server exposes.
		 */
		private List<String> tools = new ArrayList<>();

		public @Nullable String getEndpoint() {
			return this.endpoint;
		}

		public void setEndpoint(@Nullable String endpoint) {
			this.endpoint = endpoint;
		}

		public @Nullable String getInstructions() {
			return this.instructions;
		}

		public void setInstructions(@Nullable String instructions) {
			this.instructions = instructions;
		}

		public List<String> getTools() {
			return this.tools;
		}

		public void setTools(List<String> tools) {
			this.tools = tools;
		}

	}

	public static class Capabilities {

		private boolean resource = true;

		private boolean tool = true;

		private boolean prompt = true;

		private boolean completion = true;

		public boolean isResource() {
			return this.resource;
		}

		public void setResource(boolean resource) {
			this.resource = resource;
		}

		public boolean isTool() {
			return this.tool;
		}

		public void setTool(boolean tool) {
			this.tool = tool;
		}

		public boolean isPrompt() {
			return this.prompt;
		}

		public void setPrompt(boolean prompt) {
			this.prompt = prompt;
		}

		public boolean isCompletion() {
			return this.completion;
		}

		public void setCompletion(boolean completion) {
			this.completion = completion;
		}

	}

}
