/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.model;

import java.util.Collections;
import java.util.Map;

/**
 * Represents the context for tool execution in a function calling scenario.
 *
 * <p>
 * This class encapsulates a map of contextual information that can be passed to tools
 * (functions) when they are called. It provides an immutable view of the context to
 * ensure thread-safety and prevent modification after creation.
 * </p>
 *
 * <p>
 * The context is typically populated from the {@code toolContext} field of
 * {@code ToolCallingChatOptions} and is used in the function execution process.
 * </p>
 *
 * <p>
 * The context map can contain any information that is relevant to the tool execution.
 * </p>
 *
 * @author Christian Tzolov
 * @since 1.0.0
 */
public final class ToolContext {

	private final Map<String, Object> context;

	/**
	 * Constructs a new ToolContext with the given context map.
	 * @param context A map containing the tool context information. This map is wrapped
	 * in an unmodifiable view to prevent changes.
	 */
	public ToolContext(Map<String, Object> context) {
		this.context = Collections.unmodifiableMap(context);
	}

	/**
	 * Returns the immutable context map.
	 * @return An unmodifiable view of the context map.
	 */
	public Map<String, Object> getContext() {
		return this.context;
	}

}
