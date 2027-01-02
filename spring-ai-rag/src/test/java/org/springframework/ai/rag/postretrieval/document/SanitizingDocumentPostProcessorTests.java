/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.rag.postretrieval.document;

import java.net.URI;
import java.util.List;

import org.junit.jupiter.api.Test;

import org.springframework.ai.content.Media;
import org.springframework.ai.document.Document;
import org.springframework.ai.minimization.DataMinimizationPolicy;
import org.springframework.ai.minimization.RegexSensitiveDataDetector;
import org.springframework.ai.minimization.ReplacementStyle;
import org.springframework.ai.minimization.SensitiveDataPresentException;
import org.springframework.ai.rag.Query;
import org.springframework.util.MimeTypeUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests for {@link SanitizingDocumentPostProcessor}.
 *
 * @author Lordwill Kandiro
 */
class SanitizingDocumentPostProcessorTests {

	@Test
	void redactsRetrievedChunks() {
		SanitizingDocumentPostProcessor postProcessor = new SanitizingDocumentPostProcessor(maskingPolicy());

		List<Document> out = postProcessor.process(new Query("who is ada?"),
				List.of(new Document("ada@example.com works here")));

		assertThat(out.get(0).getText()).isEqualTo("[REDACTED:email] works here");
	}

	@Test
	void keepsDocumentIdentityAndMetadata() {
		SanitizingDocumentPostProcessor postProcessor = new SanitizingDocumentPostProcessor(maskingPolicy());
		Document original = Document.builder()
			.id("doc-1")
			.text("write to ada@example.com")
			.metadata("source", "hr")
			.score(0.9)
			.build();

		Document sanitized = postProcessor.process(new Query("who is ada?"), List.of(original)).get(0);

		assertThat(sanitized.getId()).isEqualTo("doc-1");
		assertThat(sanitized.getMetadata()).containsEntry("source", "hr");
		assertThat(sanitized.getScore()).isEqualTo(0.9);
		assertThat(sanitized.getText()).isEqualTo("write to [REDACTED:email]");
	}

	@Test
	void redactsEscapedSecretInRetrievedJson() {
		SanitizingDocumentPostProcessor postProcessor = new SanitizingDocumentPostProcessor(maskingPolicy());

		List<Document> out = postProcessor.process(new Query("who is ada?"),
				List.of(new Document("{\"email\":\"ada\\u0040example.com\"}")));

		assertThat(out.get(0).getText()).contains("[REDACTED:email]").doesNotContain("example.com");
	}

	@Test
	void leavesCleanTextDocumentsUnchanged() {
		SanitizingDocumentPostProcessor postProcessor = new SanitizingDocumentPostProcessor(maskingPolicy());
		Document original = new Document("no sensitive data");

		List<Document> out = postProcessor.process(new Query("hello"), List.of(original));

		assertThat(out.get(0)).isSameAs(original);
	}

	@Test
	void leavesMediaDocumentsUnchanged() {
		SanitizingDocumentPostProcessor postProcessor = new SanitizingDocumentPostProcessor(maskingPolicy());
		Document media = Document.builder()
			.media(Media.builder()
				.mimeType(MimeTypeUtils.IMAGE_PNG)
				.data(URI.create("https://example.com/a.png"))
				.build())
			.build();

		List<Document> out = postProcessor.process(new Query("image"), List.of(media));

		assertThat(out.get(0)).isSameAs(media);
	}

	@Test
	void blocksEscapedSecretThatMaskingCannotRewrite() {
		SanitizingDocumentPostProcessor postProcessor = new SanitizingDocumentPostProcessor(maskingPolicy());

		assertThatThrownBy(() -> postProcessor.process(new Query("who is ada?"),
				List.of(new Document("see {\"email\":\"ada\\u0040example.com\"}"))))
			.isInstanceOf(SensitiveDataPresentException.class);
	}

	@Test
	void failClosedThrows() {
		DataMinimizationPolicy policy = DataMinimizationPolicy.builder()
			.detector(RegexSensitiveDataDetector.defaults())
			.replacement(ReplacementStyle.MASK)
			.failClosed(true)
			.build();
		SanitizingDocumentPostProcessor postProcessor = new SanitizingDocumentPostProcessor(policy);

		assertThatThrownBy(() -> postProcessor.process(new Query("who is ada?"),
				List.of(new Document("ada@example.com works here"))))
			.isInstanceOf(SensitiveDataPresentException.class);
	}

	private static DataMinimizationPolicy maskingPolicy() {
		return DataMinimizationPolicy.builder()
			.detector(RegexSensitiveDataDetector.defaults())
			.replacement(ReplacementStyle.MASK)
			.build();
	}

}
