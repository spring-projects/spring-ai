/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp;

import java.util.function.BiPredicate;

import io.modelcontextprotocol.spec.McpSchema;

/**
 * A {@link BiPredicate} for {@link SyncMcpToolCallbackProvider} and the
 * {@link AsyncMcpToolCallbackProvider} to filter the discovered tool for the given
 * {@link McpConnectionInfo}.
 *
 * @author Ilayaperumal Gopinathan
 */
public interface McpToolFilter extends BiPredicate<McpConnectionInfo, McpSchema.Tool> {

}
