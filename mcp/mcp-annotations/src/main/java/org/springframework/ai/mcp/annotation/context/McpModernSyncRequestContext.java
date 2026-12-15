/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.annotation.context;

/**
 * The request context of a synchronous method served by a 2026-07-28 ("modern") MCP
 * server. It adds nothing to {@link McpModernRequestContext}, which carries no blocking
 * operation and so serves both programming models; a sync method may declare either type,
 * an async method declares {@code McpModernRequestContext}.
 *
 * @author Christian Tzolov
 * @since 2.1.0
 * @see McpModernRequestContext
 */
public interface McpModernSyncRequestContext extends McpModernRequestContext {

}
