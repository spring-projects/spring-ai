/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model;

/**
 * Describes an AI model's basic characteristics. Provides methods to retrieve the model's
 * name, description, and version.
 *
 * @author Christian Tzolov
 * @since 1.0.0
 */
public interface ModelDescription {

	/**
	 * Returns the name of the model.
	 * @return the name of the model
	 */
	String getName();

	/**
	 * Returns the description of the model.
	 * @return the description of the model
	 */
	default String getDescription() {
		return "";
	}

	/**
	 * Returns the version of the model.
	 * @return the version of the model
	 */
	default String getVersion() {
		return "";
	}

}
