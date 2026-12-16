/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.tool;

import java.util.List;

/**
 * Provides {@link ToolCallback} instances for tools defined in different sources.
 *
 * @author Thomas Vitale
 * @since 1.0.0
 */
public interface ToolCallbackProvider {

	ToolCallback[] getToolCallbacks();

	static ToolCallbackProvider from(List<? extends ToolCallback> toolCallbacks) {
		return new StaticToolCallbackProvider(toolCallbacks);
	}

	static ToolCallbackProvider from(ToolCallback... toolCallbacks) {
		return new StaticToolCallbackProvider(toolCallbacks);
	}

}
