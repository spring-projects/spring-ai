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

package org.springframework.ai.transformer;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.ai.document.DefaultContentFormatter;
import org.springframework.ai.document.Document;
import org.springframework.ai.document.MetadataMode;

import static org.assertj.core.api.Assertions.assertThat;

class ContentFormatTransformerTests {

	@Test
	void appliesSuppliedTemplatesAndSeparator() {
		Document document = new Document("Spring AI", Map.of("author", "Sam", "year", 2026));
		var formatter = DefaultContentFormatter.builder()
			.withTextTemplate("{content} [{metadata_string}]")
			.withMetadataTemplate("{key}={value}")
			.withMetadataSeparator(" | ")
			.build();

		new ContentFormatTransformer(formatter).apply(List.of(document));

		assertThat(document.getFormattedContent()).isEqualTo(formatter.format(document, MetadataMode.ALL));
	}

	@Test
	void retainsDocumentFormattingWhenTemplateRewriteIsDisabled() {
		Document document = new Document("Spring AI", Map.of("author", "Sam", "year", 2026));
		document.setContentFormatter(DefaultContentFormatter.builder()
			.withTextTemplate("{metadata_string} - {content}")
			.withMetadataTemplate("{key}={value}")
			.withMetadataSeparator(", ")
			.build());
		String original = document.getFormattedContent();

		new ContentFormatTransformer(DefaultContentFormatter.defaultConfig(), true).apply(List.of(document));

		assertThat(document.getFormattedContent()).isEqualTo(original);
	}

	@ParameterizedTest
	@ValueSource(booleans = { true, false })
	void mergesMetadataExclusionsRegardlessOfTemplateRewrite(boolean disableTemplateRewrite) {
		Document document = new Document("Spring AI", Map.of("author", "Sam", "year", 2026, "topic", "RAG"));
		document.setContentFormatter(DefaultContentFormatter.builder()
			.withExcludedEmbedMetadataKeys("author")
			.withExcludedInferenceMetadataKeys("year")
			.build());
		var formatter = DefaultContentFormatter.builder()
			.withExcludedEmbedMetadataKeys("year")
			.withExcludedInferenceMetadataKeys("topic")
			.build();

		new ContentFormatTransformer(formatter, disableTemplateRewrite).apply(List.of(document));

		assertThat(document.getFormattedContent(MetadataMode.EMBED)).isEqualTo("topic: RAG\n\nSpring AI");
		assertThat(document.getFormattedContent(MetadataMode.INFERENCE)).isEqualTo("author: Sam\n\nSpring AI");
	}

}
