/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.util;

import java.util.Arrays;

import org.assertj.core.api.AbstractCharSequenceAssert;
import org.assertj.core.api.Assertions;

public class TextBlockAssertion extends AbstractCharSequenceAssert<TextBlockAssertion, String> {

	protected TextBlockAssertion(String string) {
		super(string, TextBlockAssertion.class);
	}

	public static TextBlockAssertion assertThat(String actual) {
		return new TextBlockAssertion(actual);
	}

	@Override
	public TextBlockAssertion isEqualTo(Object expected) {
		Assertions.assertThat(normalizedEOL(this.actual)).isEqualTo(normalizedEOL((String) expected));
		return this;
	}

	@Override
	public TextBlockAssertion contains(CharSequence... values) {
		Assertions.assertThat(normalizedEOL(this.actual)).contains(normalizedEOL(values));
		return this;
	}

	private String normalizedEOL(CharSequence... values) {
		return Arrays.stream(values).map(CharSequence::toString).map(this::normalizedEOL).reduce("", (a, b) -> a + b);
	}

	private String normalizedEOL(String line) {
		return line.replaceAll("\r\n|\r|\n", System.lineSeparator());
	}

}
