/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.tool.definition;

import java.util.Collections;
import java.util.Map;

/**
 * Definition used by the AI model to determine when and how to call the tool.
 *
 * @author Thomas Vitale
 * @since 1.0.0
 */
public interface ToolDefinition {

	/**
	 * The tool name. Unique within the tool set provided to a model.
	 */
	String name();

	/**
	 * The tool description, used by the AI model to determine what the tool does.
	 */
	String description();

	/**
	 * The schema of the parameters used to call the tool.
	 */
	String inputSchema();

	/**
	 * The metadata associated with the tool. This can be used for filtering,
	 * categorization, and other purposes. Default implementation returns an empty map.
	 * @return an unmodifiable map of metadata key-value pairs
	 * @since 1.0.0
	 */
	default Map<String, Object> metadata() {
		return Collections.emptyMap();
	}

	/**
	 * Create a default {@link ToolDefinition} builder.
	 */
	static DefaultToolDefinition.Builder builder() {
		return DefaultToolDefinition.builder();
	}

}
