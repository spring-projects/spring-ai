/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.util.json.schema;

/**
 * The type of schema to generate for a given Java type.
 *
 * @author Thomas Vitale
 * @since 1.0.0
 */
public enum SchemaType {

	/**
	 * JSON schema.
	 */
	JSON_SCHEMA,

	/**
	 * Open API schema.
	 */
	OPEN_API_SCHEMA

}
