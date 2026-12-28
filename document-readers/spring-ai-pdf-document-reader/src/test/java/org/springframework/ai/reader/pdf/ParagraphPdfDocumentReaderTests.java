/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.reader.pdf;

import java.io.ByteArrayOutputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.destination.PDDestination;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageXYZDestination;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDDocumentOutline;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import org.springframework.ai.document.Document;
import org.springframework.ai.reader.ExtractedTextFormatter;
import org.springframework.ai.reader.pdf.config.ParagraphManager;
import org.springframework.ai.reader.pdf.config.ParagraphManager.Paragraph;
import org.springframework.ai.reader.pdf.config.PdfDocumentReaderConfig;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.entry;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

/**
 * @author Christian Tzolov
 * @author Heonwoo Kim
 * @author Vinay Reddy Kalluri
 * @author Dimitar Proynov
 */
public class ParagraphPdfDocumentReaderTests {

	@Test
	public void testPdfWithoutToc() {

		assertThatThrownBy(() ->

		new ParagraphPdfDocumentReader("classpath:/sample1.pdf",
				PdfDocumentReaderConfig.builder()
					.withPageTopMargin(0)
					.withPageBottomMargin(0)
					.withPageExtractedTextFormatter(ExtractedTextFormatter.builder()
						.withNumberOfTopTextLinesToDelete(0)
						.withNumberOfBottomTextLinesToDelete(3)
						.withNumberOfTopPagesToSkipBeforeDelete(0)
						.build())
					.withPagesPerDocument(1)
					.build()))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining(
					"Document outline (e.g. TOC) is null. Make sure the PDF document has a table of contents (TOC). If not, consider the PagePdfDocumentReader or the TikaDocumentReader instead.");

	}

	@Test
	void testPageRangesAreRejected() {
		// ParagraphPdfDocumentReader does not support page ranges; it must fail fast
		// instead of silently ignoring the configuration.
		assertThatThrownBy(() -> new ParagraphPdfDocumentReader("classpath:/sample3.pdf",
				PdfDocumentReaderConfig.builder().addPageRange(1, 2).build()))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("Page ranges are not supported by ParagraphPdfDocumentReader");
	}

	@Test
	void shouldSkipInvalidOutline() throws IOException {

		Resource basePdfResource = new ClassPathResource("sample3.pdf");

		PDDocument documentToModify;
		try (InputStream inputStream = basePdfResource.getInputStream()) {

			byte[] pdfBytes = inputStream.readAllBytes();

			documentToModify = Loader.loadPDF(pdfBytes);
		}
		PDDocumentOutline outline = documentToModify.getDocumentCatalog().getDocumentOutline();
		if (outline != null && outline.getFirstChild() != null) {
			// The bookmarks in sample3.pdf point below the headings, so move them above.
			for (PDOutlineItem item : outline.children()) {
				((PDPageXYZDestination) item.getDestination()).setTop(720);
			}
			PDOutlineItem chapter2OutlineItem = outline.getFirstChild().getNextSibling();
			if (chapter2OutlineItem != null) {

				chapter2OutlineItem.setDestination((PDDestination) null);
			}
		}
		ByteArrayOutputStream baos = new ByteArrayOutputStream();
		documentToModify.save(baos);
		documentToModify.close();

		Resource corruptedPdfResource = new ByteArrayResource(baos.toByteArray());

		ParagraphPdfDocumentReader reader = new ParagraphPdfDocumentReader(corruptedPdfResource,
				PdfDocumentReaderConfig.defaultConfig());

		List<Document> documents = assertDoesNotThrow(() -> reader.get());

		assertThat(documents).isNotNull();
		assertThat(documents).hasSize(2);
		assertThat(documents.get(0).getMetadata().get("title")).isEqualTo("Chapter 1");
		assertThat(documents.get(1).getMetadata().get("title")).isEqualTo("Chapter 3");
	}

	@Test
	void closesTheResourceInputStream() throws IOException {

		AtomicBoolean closed = new AtomicBoolean();
		Resource resource = new ByteArrayResource(new ClassPathResource("sample3.pdf").getContentAsByteArray()) {
			@Override
			public InputStream getInputStream() throws IOException {
				return new FilterInputStream(super.getInputStream()) {
					@Override
					public void close() throws IOException {
						closed.set(true);
						super.close();
					}
				};
			}
		};

		new ParagraphPdfDocumentReader(resource, PdfDocumentReaderConfig.defaultConfig());

		assertThat(closed).isTrue();
	}

	@Test
	void rejectsOutlineWithSiblingCycle() throws IOException {
		// Two childless top-level items whose next sibling links form a cycle
		Resource pdf = pdfWithOutline((a, b) -> b.getCOSObject().setItem(COSName.NEXT, a));

		assertRejected(pdf, "PDF outline contains a circular reference");
	}

	@Test
	void rejectsOutlineWithSelfReferencingSibling() throws IOException {
		Resource pdf = pdfWithOutline((a, b) -> a.getCOSObject().setItem(COSName.NEXT, a));

		assertRejected(pdf, "PDF outline contains a circular reference");
	}

	@Test
	void rejectsOutlineWithChildCycle() throws IOException {
		Resource pdf = pdfWithOutline((a, b) -> a.getCOSObject().setItem(COSName.FIRST, a));

		assertRejected(pdf, "PDF outline contains a circular reference");
	}

	@Test
	void rejectsOutlineExceedingMaximumDepth() throws IOException {
		Resource pdf = pdfWithOutline((a, b) -> {
			PDOutlineItem parent = a;
			for (int i = 0; i < 70; i++) {
				PDOutlineItem child = new PDOutlineItem();
				child.setTitle("A" + i);
				parent.addLast(child);
				parent = child;
			}
		});

		assertRejected(pdf, "PDF outline is nested deeper than the maximum of 64 levels");
	}

	@Test
	void readsOutlineWithChildrenAndSiblings() throws IOException {
		Resource pdf = pdfWithOutline((a, b) -> {
			PDOutlineItem child = new PDOutlineItem();
			child.setTitle("A1");
			a.addLast(child);
		});

		try (PDDocument document = Loader.loadPDF(pdf.getContentAsByteArray())) {
			List<Paragraph> paragraphs = new ParagraphManager(document).flatten();

			assertThat(paragraphs).extracting(Paragraph::title).containsExactly("A", "A1", "B");
			assertThat(paragraphs).extracting(Paragraph::level).containsExactly(0, 1, 0);
		}
	}

	@Test
	void readsParagraphsThatShareAPage() throws IOException {
		try (PDDocument document = new PDDocument()) {
			PDPage page = addPage(document, 700, "Cats sleep", 450, "Dogs walk", 200, "Birds fly");
			addBookmark(document, "Cats", page, 720);
			addBookmark(document, "Dogs", page, 470);
			addBookmark(document, "Birds", page, 220);

			assertThat(readTextByTitle(document)).containsExactly(entry("Cats", "Cats sleep"),
					entry("Dogs", "Dogs walk"), entry("Birds", "Birds fly"));
		}
	}

	@Test
	void readsParagraphUpToTheNextOneOnALaterPage() throws IOException {
		try (PDDocument document = new PDDocument()) {
			PDPage first = addPage(document, 700, "Cats sleep", 200, "Dogs walk");
			PDPage second = addPage(document, 700, "and run", 200, "Birds fly");
			addBookmark(document, "Cats", first, 720);
			addBookmark(document, "Dogs", first, 220);
			addBookmark(document, "Birds", second, 220);

			assertThat(readTextByTitle(document)).containsExactly(entry("Cats", "Cats sleep"),
					entry("Dogs", "Dogs walk and run"), entry("Birds", "Birds fly"));
		}
	}

	@Test
	void readsLastParagraphToTheEndOfTheDocument() throws IOException {
		try (PDDocument document = new PDDocument()) {
			addBookmark(document, "Cats", addPage(document, 700, "Cats sleep"), 720);
			addBookmark(document, "Birds", addPage(document, 700, "Birds fly"), 720);
			addPage(document, 700, "and sing");
			addPage(document, 700, "and nest");

			assertThat(readTextByTitle(document)).containsExactly(entry("Cats", "Cats sleep"),
					entry("Birds", "Birds fly and sing and nest"));
		}
	}

	@Test
	void readsParagraphsWithoutAPositionFromTheTopOfTheirPage() throws IOException {
		try (PDDocument document = new PDDocument()) {
			addBookmark(document, "Cats", addPage(document, 700, "Cats sleep"), null);
			addBookmark(document, "Dogs", addPage(document, 700, "Dogs walk"), null);

			assertThat(readTextByTitle(document)).containsExactly(entry("Cats", "Cats sleep"),
					entry("Dogs", "Dogs walk"));
		}
	}

	@Test
	void readsParagraphsFromACroppedPage() throws IOException {
		try (PDDocument document = new PDDocument()) {
			PDPage page = addPage(document, 600, "Cats sleep", 300, "Dogs walk");
			page.setCropBox(new PDRectangle(0, 100, 612, 550));
			addBookmark(document, "Cats", page, 620);
			addBookmark(document, "Dogs", page, 320);

			assertThat(readTextByTitle(document)).containsExactly(entry("Cats", "Cats sleep"),
					entry("Dogs", "Dogs walk"));
		}
	}

	private static Map<String, String> readTextByTitle(PDDocument document) throws IOException {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		document.save(out);
		Map<String, String> textByTitle = new LinkedHashMap<>();
		for (Document paragraph : new ParagraphPdfDocumentReader(new ByteArrayResource(out.toByteArray())).get()) {
			textByTitle.put((String) paragraph.getMetadata().get("title"),
					paragraph.getText().strip().replaceAll("\\s+", " "));
		}
		return textByTitle;
	}

	/**
	 * Adds a page with lines of text, given as pairs of distance from the bottom of the
	 * page and text.
	 */
	private static PDPage addPage(PDDocument document, Object... lines) throws IOException {
		PDPage page = new PDPage();
		document.addPage(page);
		try (PDPageContentStream content = new PDPageContentStream(document, page)) {
			content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
			for (int i = 0; i < lines.length; i += 2) {
				content.beginText();
				content.newLineAtOffset(72, (Integer) lines[i]);
				content.showText((String) lines[i + 1]);
				content.endText();
			}
		}
		return page;
	}

	private static void addBookmark(PDDocument document, String title, PDPage page, @Nullable Integer top) {
		PDDocumentOutline outline = document.getDocumentCatalog().getDocumentOutline();
		if (outline == null) {
			outline = new PDDocumentOutline();
			document.getDocumentCatalog().setDocumentOutline(outline);
		}
		PDOutlineItem item = outlineItem(title, page);
		if (top != null) {
			PDPageXYZDestination destination = new PDPageXYZDestination();
			destination.setPage(page);
			destination.setTop(top);
			item.setDestination(destination);
		}
		outline.addLast(item);
	}

	private static void assertRejected(Resource pdf, String message) {
		// Without cycle detection the reader never terminates and eventually fails with
		// an OutOfMemoryError, so guard against a hang while asserting the rejection.
		assertTimeoutPreemptively(Duration.ofSeconds(10),
				() -> assertThatThrownBy(() -> new ParagraphPdfDocumentReader(pdf)).isInstanceOf(RuntimeException.class)
					.rootCause()
					.isInstanceOf(IllegalStateException.class)
					.hasMessage(message));
	}

	private static Resource pdfWithOutline(BiConsumer<PDOutlineItem, PDOutlineItem> customizer) throws IOException {
		try (PDDocument document = new PDDocument()) {
			PDPage page = new PDPage();
			document.addPage(page);

			PDDocumentOutline outline = new PDDocumentOutline();
			document.getDocumentCatalog().setDocumentOutline(outline);
			PDOutlineItem a = outlineItem("A", page);
			PDOutlineItem b = outlineItem("B", page);
			outline.addLast(a);
			outline.addLast(b);
			customizer.accept(a, b);

			ByteArrayOutputStream out = new ByteArrayOutputStream();
			document.save(out);
			return new ByteArrayResource(out.toByteArray());
		}
	}

	private static PDOutlineItem outlineItem(String title, PDPage page) {
		PDOutlineItem item = new PDOutlineItem();
		item.setTitle(title);
		item.setDestination(page);
		return item;
	}

}
