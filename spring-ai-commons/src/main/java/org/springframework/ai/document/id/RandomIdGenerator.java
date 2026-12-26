/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.document.id;

import java.util.UUID;

/**
 * A random ID generator that returns a UUID.
 *
 * @author Aliakbar Jafarpour
 * @author Christian Tzolov
 */
public class RandomIdGenerator implements IdGenerator {

	@Override
	public String generateId(Object... contents) {
		return UUID.randomUUID().toString();
	}

}
