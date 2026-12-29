/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.converter;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ThinkingTagCleaner}.
 *
 * @author liugddx
 */
class ThinkingTagCleanerTest {

	@Test
	void shouldRemoveAmazonNovaThinkingTags() {
		var cleaner = new ThinkingTagCleaner();
		String input = "<thinking>My reasoning process</thinking>Actual content";
		String result = cleaner.clean(input);
		assertThat(result).isEqualTo("Actual content");
	}

	@Test
	void shouldRemoveQwenThinkTags() {
		var cleaner = new ThinkingTagCleaner();
		String input = "<think>Let me think about this</think>Actual content";
		String result = cleaner.clean(input);
		assertThat(result).isEqualTo("Actual content");
	}

	@Test
	void shouldRemoveReasoningTags() {
		var cleaner = new ThinkingTagCleaner();
		String input = "<reasoning>Step by step reasoning</reasoning>Actual content";
		String result = cleaner.clean(input);
		assertThat(result).isEqualTo("Actual content");
	}

	@Test
	void shouldRemoveMultilineThinkingTags() {
		var cleaner = new ThinkingTagCleaner();
		String input = """
				<thinking>
				Line 1 of thinking
				Line 2 of thinking
				</thinking>
				Actual content""";
		String result = cleaner.clean(input);
		assertThat(result).isEqualTo("Actual content");
	}

	@Test
	void shouldRemoveMultipleThinkingTags() {
		var cleaner = new ThinkingTagCleaner();
		String input = "<thinking>First</thinking><think>Second</think><reasoning>Third</reasoning>Actual content";
		String result = cleaner.clean(input);
		assertThat(result).isEqualTo("Actual content");
	}

	@Test
	void shouldBeCaseInsensitive() {
		var cleaner = new ThinkingTagCleaner();
		String input = "<THINKING>UPPER CASE</THINKING>Actual content";
		String result = cleaner.clean(input);
		assertThat(result).isEqualTo("Actual content");
	}

	@Test
	void shouldRemoveMarkdownThinkingBlocks() {
		var cleaner = new ThinkingTagCleaner();
		String input = """
				```thinking
				This is markdown thinking
				```
				Actual content""";
		String result = cleaner.clean(input);
		assertThat(result).isEqualTo("Actual content");
	}

	@Test
	void shouldHandleEmptyInput() {
		var cleaner = new ThinkingTagCleaner();
		assertThat(cleaner.clean("")).isEmpty();
		assertThat(cleaner.clean(null)).isNull();
	}

	@Test
	void shouldHandleContentWithoutTags() {
		var cleaner = new ThinkingTagCleaner();
		String input = "Just regular content";
		String result = cleaner.clean(input);
		assertThat(result).isEqualTo(input);
	}

	@Test
	void shouldSupportCustomPatterns() {
		var cleaner = new ThinkingTagCleaner("(?s)<custom>.*?</custom>\\s*");
		String input = "<custom>Custom tag content</custom>Actual content";
		String result = cleaner.clean(input);
		assertThat(result).isEqualTo("Actual content");
	}

	@Test
	void shouldSupportBuilderWithoutDefaultPatterns() {
		var cleaner = ThinkingTagCleaner.builder()
			.withoutDefaultPatterns()
			.addPattern("(?s)<mytag>.*?</mytag>\\s*")
			.build();

		String input = "<thinking>Should remain</thinking><mytag>Should be removed</mytag>Content";
		String result = cleaner.clean(input);
		assertThat(result).isEqualTo("<thinking>Should remain</thinking>Content");
	}

	@Test
	void shouldSupportBuilderWithAdditionalPatterns() {
		var cleaner = ThinkingTagCleaner.builder().addPattern("(?s)<custom>.*?</custom>\\s*").build();

		String input = "<thinking>Removed</thinking><custom>Also removed</custom>Content";
		String result = cleaner.clean(input);
		assertThat(result).isEqualTo("Content");
	}

	@Test
	void shouldThrowExceptionWhenPatternsAreNull() {
		assertThatThrownBy(() -> new ThinkingTagCleaner((String[]) null)).isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("patternStrings cannot be null");
	}

	@Test
	void shouldThrowExceptionWhenPatternsAreEmpty() {
		assertThatThrownBy(() -> new ThinkingTagCleaner(new String[0])).isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("patternStrings cannot be empty");
	}

	@Test
	void shouldApplyOnlyCustomPatternsWhenDefaultsDisabled() {
		var cleaner = ThinkingTagCleaner.builder()
			.withoutDefaultPatterns()
			.addPattern("(?s)<a>.*?</a>\\s*")
			.addPattern("(?s)<b>.*?</b>\\s*")
			.build();

		String input = "<thinking>kept</thinking><a>first</a><b>second</b>Content";
		String result = cleaner.clean(input);
		// Default <thinking> patterns are disabled; both custom patterns are applied.
		assertThat(result).isEqualTo("<thinking>kept</thinking>Content");
	}

	@Test
	void shouldThrowWhenBuildingWithoutDefaultPatternsAndNoCustomPattern() {
		// withoutDefaultPatterns() must actually clear the defaults, so building with no
		// custom pattern added yields no patterns at all rather than silently retaining
		// the defaults.
		assertThatThrownBy(() -> ThinkingTagCleaner.builder().withoutDefaultPatterns().build())
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("patterns cannot be empty");
	}

}
