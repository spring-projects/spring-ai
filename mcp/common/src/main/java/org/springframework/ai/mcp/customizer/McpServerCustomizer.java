/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.customizer;

/**
 * Callback interface that can be implemented by beans wishing to customize an
 * auto-configured MCP server component, such as the server or its transport, before it is
 * built.
 * <p>
 * The type parameter selects which builder the customizer applies to. Use for example
 * {@code McpServerCustomizer<io.modelcontextprotocol.modern.server.McpServer.Builder>}
 * for the 2026-07-28 ("modern") server, or
 * {@code McpServerCustomizer<WebMvcStreamableServerTransportProvider.Builder>} for the
 * WebMVC Streamable HTTP transport. Customizers are applied in
 * {@link org.springframework.core.Ordered order}.
 *
 * @param <B> the type of the builder to customize, e.g.
 * {@link io.modelcontextprotocol.modern.server.McpServer.Builder}
 * @author Daniel Garnier-Moiroux
 * @since 2.1.0
 * @see McpClientCustomizer
 */
@FunctionalInterface
public interface McpServerCustomizer<B> {

	/**
	 * Customize the given builder.
	 * @param builder the builder to customize
	 */
	void customize(B builder);

}
