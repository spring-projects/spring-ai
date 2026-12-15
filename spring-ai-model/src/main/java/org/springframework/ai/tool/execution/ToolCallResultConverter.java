/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.tool.execution;

import java.lang.reflect.Type;

import org.jspecify.annotations.Nullable;

/**
 * A functional interface to convert tool call results to a String that can be sent back
 * to the AI model.
 *
 * @author Thomas Vitale
 * @since 1.0.0
 */
@FunctionalInterface
public interface ToolCallResultConverter {

	/**
	 * Given an Object returned by a tool, convert it to a String compatible with the
	 * given class type.
	 */
	String convert(@Nullable Object result, @Nullable Type returnType);

}
