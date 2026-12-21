/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.reader;

import java.util.Collections;
import java.util.Map;

public class EmptyJsonMetadataGenerator implements JsonMetadataGenerator {

	private static final Map<String, Object> EMPTY_MAP = Collections.emptyMap();

	@Override
	public Map<String, Object> generate(Map<String, Object> jsonMap) {
		return EMPTY_MAP;
	}

}
