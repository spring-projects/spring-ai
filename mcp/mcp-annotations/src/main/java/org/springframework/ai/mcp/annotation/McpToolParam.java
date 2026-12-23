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
 * @author Christian Tzolov
 */
@Target({ ElementType.PARAMETER, ElementType.FIELD, ElementType.ANNOTATION_TYPE })
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface McpToolParam {

	/**
	 * Whether the tool argument is required.
	 */
	boolean required() default true;

	/**
	 * The description of the tool argument.
	 */
	String description() default "";

	/**
	 * Whether Streamable HTTP clients must also send this parameter as the
	 * {@code Mcp-Param-<name>} header: the parameter's schema carries the
	 * {@code x-mcp-header} keyword of the 2026-07-28 revision with the parameter name as
	 * its value, and the modern transports hand the header to the SDK, which rejects a
	 * call that omits the header or whose header and argument disagree with
	 * {@code -32020}, so the header is mandatory for that tool. Only parameters whose
	 * schema type is string, integer or boolean may be mirrored; other types are rejected
	 * at startup. Read on method parameters only: on a field of a parameter type the flag
	 * has no effect.
	 * @since 2.1.0
	 */
	boolean header() default false;

}
