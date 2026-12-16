/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.reader;

import java.util.Map;

@FunctionalInterface
public interface JsonMetadataGenerator {

	/**
	 * The input is the JSON document represented as a map, the output are the fields
	 * extracted from the input map that will be used as metadata.
	 * @param jsonMap json document map
	 * @return json metadata map
	 */
	Map<String, Object> generate(Map<String, Object> jsonMap);

}
