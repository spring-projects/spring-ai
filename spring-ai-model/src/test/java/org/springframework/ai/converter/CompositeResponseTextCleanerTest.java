/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.converter;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link CompositeResponseTextCleaner}.
 *
 * @author liugddx
 */
class CompositeResponseTextCleanerTest {

	@Test
	void shouldApplyCleanersInOrder() {
		var cleaner = CompositeResponseTextCleaner.builder()
			.addCleaner(text -> text.replace("A", "B"))
			.addCleaner(text -> text.replace("B", "C"))
			.build();

		String result = cleaner.clean("AAA");
		assertThat(result).isEqualTo("CCC");
	}

	@Test
	void shouldWorkWithSingleCleaner() {
		var cleaner = new CompositeResponseTextCleaner(text -> text.trim());
		String result = cleaner.clean("  content  ");
		assertThat(result).isEqualTo("content");
	}

	@Test
	void shouldWorkWithMultipleCleaners() {
		var cleaner = new CompositeResponseTextCleaner(new WhitespaceCleaner(), new ThinkingTagCleaner(),
				new MarkdownCodeBlockCleaner());

		String input = """
				<thinking>Reasoning</thinking>
				```json
				{"key": "value"}
				```
				""";
		String result = cleaner.clean(input);
		assertThat(result).isEqualTo("{\"key\": \"value\"}");
	}

	@Test
	void shouldHandleComplexPipeline() {
		var cleaner = CompositeResponseTextCleaner.builder()
			.addCleaner(new WhitespaceCleaner())
			.addCleaner(new ThinkingTagCleaner())
			.addCleaner(new MarkdownCodeBlockCleaner())
			.addCleaner(new WhitespaceCleaner())
			.build();

		String input = """

				<thinking>Let me analyze this</thinking>
				<think>Qwen style thinking</think>

				```json
				{
					"result": "test"
				}
				```

				""";

		String result = cleaner.clean(input);
		assertThat(result).isEqualTo("{\n\t\"result\": \"test\"\n}");
	}

	@Test
	void shouldThrowExceptionWhenCleanersIsNull() {
		assertThatThrownBy(() -> CompositeResponseTextCleaner.builder().addCleaner(null))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("cleaner cannot be null");
	}

	@Test
	void shouldHandleEmptyCleanersList() {
		var cleaner = new CompositeResponseTextCleaner();
		String input = "test content";
		String result = cleaner.clean(input);
		assertThat(result).isEqualTo(input);
	}

}
