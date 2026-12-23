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

	/**
	 * Optional icons for clients that render a catalogue.
	 * @since 2.1.0
	 */
	McpIcon[] icons() default {};

	/**
	 * Client capabilities the prompt cannot work without. A client whose request does not
	 * declare all of them is answered with JSON-RPC error {@code -32021 Missing required
	 * client capability}, listing the missing ones, before the method runs.
	 * <p>
	 * Input the prompt can do without is requested only when
	 * {@code McpModernSyncRequestContext.clientCapabilities()} declares its capability,
	 * and needs no entry here.
	 * <p>
	 * Only honoured by the 2026-07-28 ("modern") MCP server. The legacy servers ignore
	 * it, because their request context checks the capabilities the client sent at
	 * initialization.
	 * <p>
	 * {@code experimental} and extension capabilities cannot be required this way; a
	 * method that depends on one is registered programmatically with
	 * {@code ClientCapabilities}.
	 * @since 2.1.0
	 */
	McpClientCapability[] requiredCapabilities() default {};

}
