/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.template;

/**
 * Validation modes for template renderers.
 *
 * @author Thomas Vitale
 * @since 1.0.0
 */
public enum ValidationMode {

	/**
	 * If the validation fails, an exception is thrown. This is the default mode.
	 */
	THROW,

	/**
	 * If the validation fails, a warning is logged. The template is rendered with the
	 * missing placeholders/variables. This mode is not recommended for production use.
	 */
	WARN,

	/**
	 * No validation is performed.
	 */
	NONE

}
