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

import org.springframework.ai.mcp.annotation.context.DefaultMetaProvider;
import org.springframework.ai.mcp.annotation.context.MetaProvider;

/**
 * Marks a method as a MCP Prompt.
 *
 * @author Christian Tzolov
 * @author Vadzim Shurmialiou
 * @author Craig Walls
 */
@Target({ ElementType.METHOD, ElementType.ANNOTATION_TYPE })
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface McpPrompt {

	/**
	 * Unique identifier for the prompt
	 */
	String name() default "";

	/**
	 * Optional human-readable name of the prompt for display purposes.
	 */
	String title() default "";

	/**
	 * Optional human-readable description.
	 */
	String description() default "";

	/**
	 * Optional meta provider class that implements the MetaProvider interface. Used to
	 * provide additional metadata for the prompt. Defaults to {@link DefaultMetaProvider
	 * DefaultMetaProvider.class} if not specified.
	 */
	Class<? extends MetaProvider> metaProvider() default DefaultMetaProvider.class;

}
