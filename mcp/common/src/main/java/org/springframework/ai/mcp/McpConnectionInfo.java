/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp;

import io.modelcontextprotocol.client.McpAsyncClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.spec.McpSchema;
import org.jspecify.annotations.Nullable;

import org.springframework.util.Assert;

/**
 * MCP connection info record containing the client and server related metadata.
 *
 * @param clientCapabilities the MCP client capabilities
 * @param clientInfo the MCP client information
 * @param initializeResult the MCP server initialization result
 * @author Ilayaperumal Gopinathan
 * @author Christian Tzolov
 * @author Dimitar Proynov
 */
public record McpConnectionInfo(// @formatter:off
	McpSchema.ClientCapabilities clientCapabilities,
	McpSchema.Implementation clientInfo,
	McpSchema.@Nullable InitializeResult initializeResult) { // @formatter:on

	/**
	 * Creates a new Builder instance for constructing McpConnectionInfo.
	 * @return a new Builder instance
	 */
	public static Builder builder() {
		return new Builder();
	}

	/**
	 * Creates the connection info describing the given synchronous MCP client.
	 * @param mcpClient the MCP client to describe
	 * @return the connection info for {@code mcpClient}
	 */
	public static McpConnectionInfo from(McpSyncClient mcpClient) {
		return builder().clientCapabilities(mcpClient.getClientCapabilities())
			.clientInfo(mcpClient.getClientInfo())
			.initializeResult(mcpClient.getCurrentInitializationResult())
			.build();
	}

	/**
	 * Creates the connection info describing the given asynchronous MCP client.
	 * @param mcpClient the MCP client to describe
	 * @return the connection info for {@code mcpClient}
	 */
	public static McpConnectionInfo from(McpAsyncClient mcpClient) {
		return builder().clientCapabilities(mcpClient.getClientCapabilities())
			.clientInfo(mcpClient.getClientInfo())
			.initializeResult(mcpClient.getCurrentInitializationResult())
			.build();
	}

	/**
	 * Builder class for constructing McpConnectionInfo instances.
	 */
	public static final class Builder {

		private McpSchema.@Nullable ClientCapabilities clientCapabilities;

		private McpSchema.@Nullable Implementation clientInfo;

		private McpSchema.@Nullable InitializeResult initializeResult;

		/**
		 * Private constructor to enforce builder pattern.
		 */
		private Builder() {
		}

		/**
		 * Sets the client capabilities.
		 * @param clientCapabilities the MCP client capabilities
		 * @return this builder instance for method chaining
		 */
		public Builder clientCapabilities(McpSchema.ClientCapabilities clientCapabilities) {
			this.clientCapabilities = clientCapabilities;
			return this;
		}

		/**
		 * Sets the client information.
		 * @param clientInfo the MCP client information
		 * @return this builder instance for method chaining
		 */
		public Builder clientInfo(McpSchema.Implementation clientInfo) {
			this.clientInfo = clientInfo;
			return this;
		}

		/**
		 * Sets the initialize result.
		 * @param initializeResult the MCP server initialization result
		 * @return this builder instance for method chaining
		 */
		public Builder initializeResult(McpSchema.InitializeResult initializeResult) {
			this.initializeResult = initializeResult;
			return this;
		}

		/**
		 * Builds and returns a new McpConnectionInfo instance with the configured values.
		 * @return a new McpConnectionInfo instance
		 */
		public McpConnectionInfo build() {
			Assert.state(this.clientCapabilities != null, "clientCapabilities should not be null");
			Assert.state(this.clientInfo != null, "clientInfo should not be null");
			return new McpConnectionInfo(this.clientCapabilities, this.clientInfo, this.initializeResult);
		}

	}

}
