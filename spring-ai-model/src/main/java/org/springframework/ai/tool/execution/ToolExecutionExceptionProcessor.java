/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.tool.execution;

/**
 * A functional interface to process a {@link ToolExecutionException} by either converting
 * the error message to a String that can be sent back to the AI model or throwing an
 * exception to be handled by the caller.
 *
 * @author Thomas Vitale
 * @since 1.0.0
 */
@FunctionalInterface
public interface ToolExecutionExceptionProcessor {

	/**
	 * Convert an exception thrown by a tool to a String that can be sent back to the AI
	 * model or throw an exception to be handled by the caller.
	 */
	String process(ToolExecutionException exception);

}
