/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.test;

import org.jspecify.annotations.Nullable;

/**
 * Utility class for escaping curly brackets in strings
 *
 * @author Christian Tzolov
 *
 */
public final class CurlyBracketEscaper {

	private CurlyBracketEscaper() {
		// prevents instantiation.
	}

	/**
	 * Escapes all curly brackets in the input string by adding a backslash before them
	 * @param input The string containing curly brackets to escape
	 * @return The string with escaped curly brackets
	 */
	public static @Nullable String escapeCurlyBrackets(@Nullable String input) {
		if (input == null) {
			return null;
		}
		return input.replace("{", "\\{").replace("}", "\\}");
	}

	/**
	 * Unescapes previously escaped curly brackets by removing the backslashes
	 * @param input The string containing escaped curly brackets
	 * @return The string with unescaped curly brackets
	 */
	public static @Nullable String unescapeCurlyBrackets(@Nullable String input) {
		if (input == null) {
			return null;
		}
		return input.replace("\\{", "{").replace("\\}", "}");
	}

}
