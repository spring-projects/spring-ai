/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.tool.support;

import java.lang.reflect.Method;

import org.springframework.ai.tool.definition.DefaultToolDefinition;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.util.json.schema.JsonSchemaGenerator;
import org.springframework.util.Assert;

/**
 * Utility class for creating {@link ToolDefinition} builders and instances from Java
 * {@link Method} objects.
 * <p>
 * This class provides static methods to facilitate the construction of
 * {@link ToolDefinition} objects by extracting relevant metadata from Java reflection
 * {@link Method} instances.
 * </p>
 *
 * @author Mark Pollack
 * @since 1.0.0
 */
public final class ToolDefinitions {

	private ToolDefinitions() {
		// prevents instantiation.
	}

	/**
	 * Create a default {@link ToolDefinition} builder from a {@link Method}.
	 */
	public static DefaultToolDefinition.Builder builder(Method method) {
		Assert.notNull(method, "method cannot be null");
		return DefaultToolDefinition.builder()
			.name(ToolUtils.getToolName(method))
			.description(ToolUtils.getToolDescription(method))
			.inputSchema(JsonSchemaGenerator.generateForMethodInput(method))
			.metadata(ToolUtils.getToolMetadata(method));
	}

	/**
	 * Create a default {@link ToolDefinition} instance from a {@link Method}.
	 */
	public static ToolDefinition from(Method method) {
		return builder(method).build();
	}

}
