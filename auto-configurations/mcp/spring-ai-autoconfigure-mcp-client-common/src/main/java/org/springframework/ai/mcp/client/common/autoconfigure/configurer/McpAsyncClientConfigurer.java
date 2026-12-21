/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.client.common.autoconfigure.configurer;

import java.util.List;

import io.modelcontextprotocol.client.McpClient;

import org.springframework.ai.mcp.customizer.McpClientCustomizer;
import org.springframework.util.Assert;

public class McpAsyncClientConfigurer {

	private List<McpClientCustomizer<McpClient.AsyncSpec>> customizers;

	public McpAsyncClientConfigurer(List<McpClientCustomizer<McpClient.AsyncSpec>> customizers) {
		Assert.notNull(customizers, "customizers must not be null");
		this.customizers = customizers;
	}

	public McpClient.AsyncSpec configure(String name, McpClient.AsyncSpec spec) {
		applyCustomizers(name, spec);
		return spec;
	}

	private void applyCustomizers(String name, McpClient.AsyncSpec spec) {
		if (this.customizers != null) {
			for (McpClientCustomizer<McpClient.AsyncSpec> customizer : this.customizers) {
				customizer.customize(name, spec);
			}
		}
	}

}
