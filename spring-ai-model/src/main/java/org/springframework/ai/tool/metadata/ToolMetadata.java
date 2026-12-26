/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.tool.metadata;

import java.lang.reflect.Method;

import org.springframework.ai.tool.support.ToolUtils;
import org.springframework.util.Assert;

/**
 * Metadata about a tool specification and execution.
 *
 * @author Thomas Vitale
 * @since 1.0.0
 */
public interface ToolMetadata {

	/**
	 * Whether the tool result should be returned directly or passed back to the model.
	 */
	default boolean returnDirect() {
		return false;
	}

	/**
	 * Whether a call of the tool needs a person's confirmation before it runs.
	 * {@link org.springframework.ai.model.tool.DefaultToolCallingManager} refuses to run
	 * such a call without a decision, and the tool-calling loop pauses on it; see
	 * {@link org.springframework.ai.model.tool.ToolCallDecisions}. A custom
	 * {@link org.springframework.ai.model.tool.ToolCallingManager} has to check it
	 * itself.
	 * @since 2.1.0
	 */
	default boolean requiresConfirmation() {
		return false;
	}

	/**
	 * Create a default {@link ToolMetadata} builder.
	 */
	static DefaultToolMetadata.Builder builder() {
		return DefaultToolMetadata.builder();
	}

	/**
	 * Create a default {@link ToolMetadata} instance from a {@link Method}.
	 */
	static ToolMetadata from(Method method) {
		Assert.notNull(method, "method cannot be null");
		return DefaultToolMetadata.builder()
			.returnDirect(ToolUtils.getToolReturnDirect(method))
			.requiresConfirmation(ToolUtils.getToolRequiresConfirmation(method))
			.build();
	}

}
