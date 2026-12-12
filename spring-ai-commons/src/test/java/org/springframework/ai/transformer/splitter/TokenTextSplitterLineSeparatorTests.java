/*
 * Copyright 2023-present the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.springframework.ai.transformer.splitter;

import java.util.List;

import org.junit.jupiter.api.Test;

import org.springframework.ai.document.Document;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The keepSeparator=false path replaces line separators with spaces. It must do that for
 * the line endings present in the text, not for the line ending of the machine running
 * the code.
 */
class TokenTextSplitterLineSeparatorTests {

	@Test
	void replacesWindowsLineEndingsWhenKeepSeparatorIsDisabled() {
		TokenTextSplitter splitter = TokenTextSplitter.builder().withKeepSeparator(false).build();
		String text = "First sentence.\r\nSecond sentence.\r\nThird sentence.";

		List<Document> chunks = splitter.apply(List.of(new Document(text)));

		assertThat(chunks).hasSize(1);
		assertThat(chunks.get(0).getText()).doesNotContain("\r")
			.isEqualTo("First sentence. Second sentence. Third sentence.");
	}

	@Test
	void replacesUnixLineEndingsWhenKeepSeparatorIsDisabled() {
		TokenTextSplitter splitter = TokenTextSplitter.builder().withKeepSeparator(false).build();
		String text = "First sentence.\nSecond sentence.\nThird sentence.";

		List<Document> chunks = splitter.apply(List.of(new Document(text)));

		assertThat(chunks).hasSize(1);
		assertThat(chunks.get(0).getText()).isEqualTo("First sentence. Second sentence. Third sentence.");
	}

	@Test
	void replacesOldMacLineEndingsWhenKeepSeparatorIsDisabled() {
		TokenTextSplitter splitter = TokenTextSplitter.builder().withKeepSeparator(false).build();
		String text = "First sentence.\rSecond sentence.\rThird sentence.";

		List<Document> chunks = splitter.apply(List.of(new Document(text)));

		assertThat(chunks).hasSize(1);
		assertThat(chunks.get(0).getText()).doesNotContain("\r")
			.isEqualTo("First sentence. Second sentence. Third sentence.");
	}

}
