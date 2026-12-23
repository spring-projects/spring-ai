/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.observation;

import java.util.List;
import java.util.Map;
import java.util.StringJoiner;

/**
 * Utilities for observability.
 *
 * @author Thomas Vitale
 */
public final class ObservabilityHelper {

	private ObservabilityHelper() {
	}

	public static String concatenateEntries(Map<String, Object> keyValues) {
		var keyValuesJoiner = new StringJoiner(", ", "[", "]");
		keyValues.forEach((key, value) -> keyValuesJoiner.add("\"" + key + "\":\"" + value + "\""));
		return keyValuesJoiner.toString();
	}

	public static String concatenateStrings(List<String> strings) {
		var stringsJoiner = new StringJoiner(", ", "[", "]");
		strings.forEach(string -> stringsJoiner.add("\"" + string + "\""));
		return stringsJoiner.toString();
	}

}
