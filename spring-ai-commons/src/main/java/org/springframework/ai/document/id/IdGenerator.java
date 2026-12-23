/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.document.id;

/**
 * Interface for generating unique document IDs.
 *
 * @author Aliakbar Jafarpour
 * @author Christian Tzolov
 */
public interface IdGenerator {

	/**
	 * Generate a unique ID for the given content. Note: some generator, such as the
	 * random generator might not depend on or use the content parameters.
	 * @param contents the content to generate an ID for.
	 * @return the generated ID.
	 */
	String generateId(Object... contents);

}
