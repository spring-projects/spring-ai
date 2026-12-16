/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.client.common.autoconfigure.configurer;

import java.util.List;

import io.modelcontextprotocol.client.McpClient;

import org.springframework.ai.mcp.customizer.McpClientCustomizer;
import org.springframework.util.Assert;

/**
 * Configurer class for customizing MCP synchronous clients.
 *
 * <p>
 * This class manages a collection of {@link McpClientCustomizer<McpClient.SyncSpec>}
 * instances that can be applied to customize the configuration of MCP synchronous clients
 * during their creation.
 *
 * <p>
 * The configurer applies customizations in the order they are registered, allowing for
 * sequential modifications to the client specifications.
 *
 * @see McpClientCustomizer
 * @see McpClient.SyncSpec
 */
public class McpSyncClientConfigurer {

	private List<McpClientCustomizer<McpClient.SyncSpec>> customizers;

	public McpSyncClientConfigurer(List<McpClientCustomizer<McpClient.SyncSpec>> customizers) {
		Assert.notNull(customizers, "customizers must not be null");
		this.customizers = customizers;
	}

	/**
	 * Configures an MCP sync client specification by applying all registered customizers.
	 * @param name the name of the client being configured
	 * @param spec the specification to customize
	 * @return the customized specification
	 */
	public McpClient.SyncSpec configure(String name, McpClient.SyncSpec spec) {
		applyCustomizers(name, spec);
		return spec;
	}

	/**
	 * Applies all registered customizers to the given specification.
	 *
	 * <p>
	 * Customizers are applied in the order they were registered. If no customizers are
	 * registered, this method has no effect.
	 * @param name the name of the client being customized
	 * @param spec the specification to customize
	 */
	private void applyCustomizers(String name, McpClient.SyncSpec spec) {
		if (this.customizers != null) {
			for (McpClientCustomizer<McpClient.SyncSpec> customizer : this.customizers) {
				customizer.customize(name, spec);
			}
		}
	}

}
