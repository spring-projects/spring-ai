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
 * An icon of a tool, resource or prompt, published in its definition so that clients can
 * render it. Used inside {@link McpTool#icons()}, {@link McpResource#icons()} and
 * {@link McpPrompt#icons()}.
 *
 * @author Christian Tzolov
 * @since 2.1.0
 */
@Documented
@Target(ElementType.ANNOTATION_TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface McpIcon {

	/**
	 * The icon location: an {@code https://} URL or a {@code data:} URI.
	 */
	String src();

	/**
	 * Optional MIME type, for example {@code image/png} or {@code image/svg+xml}.
	 */
	String mimeType() default "";

	/**
	 * Optional size hints such as {@code "48x48"}, or {@code "any"} for scalable icons.
	 */
	String[] sizes() default {};

	/**
	 * Optional theme the icon is designed for: {@code "light"} or {@code "dark"}.
	 */
	String theme() default "";

}
