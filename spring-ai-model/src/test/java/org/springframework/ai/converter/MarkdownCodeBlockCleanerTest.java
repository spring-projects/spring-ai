/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.converter;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link MarkdownCodeBlockCleaner}.
 *
 * @author MKP999
 */
class MarkdownCodeBlockCleanerTest {

	@Test
	void shouldRemoveMultilineCodeBlockWithLanguageIdentifier() {
		MarkdownCodeBlockCleaner cleaner = new MarkdownCodeBlockCleaner();
		String input = "```json\n{\"key\": \"value\"}\n```";
		String result = cleaner.clean(input);
		assertThat(result).isEqualTo("{\"key\": \"value\"}");
	}

	@Test
	void shouldRemoveMultilineCodeBlockWithoutLanguageIdentifier() {
		MarkdownCodeBlockCleaner cleaner = new MarkdownCodeBlockCleaner();
		String input = "```\n{\"key\": \"value\"}\n```";
		String result = cleaner.clean(input);
		assertThat(result).isEqualTo("{\"key\": \"value\"}");
	}

	@Test
	void shouldRemoveSingleLineCodeBlockWithoutLanguageIdentifier() {
		MarkdownCodeBlockCleaner cleaner = new MarkdownCodeBlockCleaner();
		String input = "```{\"key\": \"value\"}```";
		String result = cleaner.clean(input);
		assertThat(result).isEqualTo("{\"key\": \"value\"}");
	}

	@Test
	void shouldReturnNullForNullInput() {
		MarkdownCodeBlockCleaner cleaner = new MarkdownCodeBlockCleaner();
		assertThat(cleaner.clean(null)).isNull();
	}

	@Test
	void shouldReturnEmptyForEmptyInput() {
		MarkdownCodeBlockCleaner cleaner = new MarkdownCodeBlockCleaner();
		assertThat(cleaner.clean("")).isEmpty();
	}

	@Test
	void shouldNotModifyTextWithoutCodeBlocks() {
		MarkdownCodeBlockCleaner cleaner = new MarkdownCodeBlockCleaner();
		String input = "plain text without code blocks";
		assertThat(cleaner.clean(input)).isEqualTo(input);
	}

	@Test
	void shouldHandleMalformedInput() {
		MarkdownCodeBlockCleaner cleaner = new MarkdownCodeBlockCleaner();
		assertThat(cleaner.clean("")).isEmpty();
		assertThat(cleaner.clean("`")).isEqualTo("`");
		assertThat(cleaner.clean("```")).isEqualTo("```");
		assertThat(cleaner.clean("``````")).isEqualTo("``````");
		assertThat(cleaner.clean("```````")).isEqualTo("`");
	}

}
