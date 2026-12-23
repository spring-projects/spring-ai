/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a method parameter as a MCP Argument.
 *
 * @author Christian Tzolov
 */
@Target({ ElementType.METHOD, ElementType.ANNOTATION_TYPE, ElementType.PARAMETER })
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface McpArg {

	/**
	 * Argument name.
	 */
	String name() default "";

	/**
	 * Argument description.
	 */
	String description() default "";

	/**
	 * Optional human-readable title of the argument, for display.
	 * @since 2.1.0
	 */
	String title() default "";

	/**
	 * True if this argument is required. false if this argument is optional.
	 */
	boolean required() default false;

}
