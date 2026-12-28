/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.reader.pdf;

import java.awt.Rectangle;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.apache.pdfbox.pdfparser.PDFParser;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.jspecify.annotations.Nullable;

import org.springframework.ai.document.Document;
import org.springframework.ai.document.DocumentReader;
import org.springframework.ai.reader.pdf.config.ParagraphManager;
import org.springframework.ai.reader.pdf.config.ParagraphManager.Paragraph;
import org.springframework.ai.reader.pdf.config.PdfDocumentReaderConfig;
import org.springframework.ai.reader.pdf.layout.PDFLayoutTextStripperByArea;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.core.io.Resource;
import org.springframework.util.Assert;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

/**
 * Uses the PDF catalog (e.g. TOC) information to split the input PDF into text paragraphs
 * and output a single {@link Document} per paragraph.
 *
 * This class provides methods for reading and processing PDF documents. It uses the
 * Apache PDFBox library for parsing PDF content and converting it into text paragraphs.
 * The paragraphs are grouped into {@link Document} objects.
 *
 * @author Christian Tzolov
 * @author Heonwoo Kim
 * @author Vinay Reddy Kalluri
 */
public class ParagraphPdfDocumentReader implements DocumentReader {

	// Constants for metadata keys
	private static final String METADATA_START_PAGE = "page_number";

	private static final String METADATA_END_PAGE = "end_page_number";

	private static final String METADATA_TITLE = "title";

	private static final String METADATA_LEVEL = "level";

	private static final String METADATA_FILE_NAME = "file_name";

	protected final PDDocument document;

	private final Log logger = LogFactory.getLog(getClass());

	private final ParagraphManager paragraphTextExtractor;

	protected @Nullable String resourceFileName;

	private PdfDocumentReaderConfig config;

	/**
	 * Constructs a ParagraphPdfDocumentReader using a resource URL.
	 * @param resourceUrl The URL of the PDF resource.
	 */
	public ParagraphPdfDocumentReader(String resourceUrl) {
		this(new DefaultResourceLoader().getResource(resourceUrl));
	}

	/**
	 * Constructs a ParagraphPdfDocumentReader using a resource.
	 * @param pdfResource The PDF resource.
	 */
	public ParagraphPdfDocumentReader(Resource pdfResource) {
		this(pdfResource, PdfDocumentReaderConfig.defaultConfig());
	}

	/**
	 * Constructs a ParagraphPdfDocumentReader using a resource URL and a configuration.
	 * @param resourceUrl The URL of the PDF resource.
	 * @param config The configuration for PDF document processing.
	 */
	public ParagraphPdfDocumentReader(String resourceUrl, PdfDocumentReaderConfig config) {
		this(new DefaultResourceLoader().getResource(resourceUrl), config);
	}

	/**
	 * Constructs a ParagraphPdfDocumentReader using a resource and a configuration.
	 * @param pdfResource The PDF resource.
	 * @param config The configuration for PDF document processing.
	 */
	public ParagraphPdfDocumentReader(Resource pdfResource, PdfDocumentReaderConfig config) {

		Assert.isTrue(!config.hasPageRanges(),
				"Page ranges are not supported by ParagraphPdfDocumentReader; use PagePdfDocumentReader instead.");

		try (InputStream inputStream = pdfResource.getInputStream()) {
			PDFParser pdfParser = new PDFParser(new org.apache.pdfbox.io.RandomAccessReadBuffer(inputStream));
			this.document = pdfParser.parse();

			this.config = config;

			this.paragraphTextExtractor = new ParagraphManager(this.document);

			this.resourceFileName = pdfResource.getFilename();
		}
		catch (IllegalArgumentException iae) {
			throw iae;
		}
		catch (Exception e) {
			throw new RuntimeException(e);
		}
	}

	/**
	 * Reads and processes the PDF document to extract paragraphs.
	 * @return A list of {@link Document} objects representing paragraphs.
	 */
	@Override
	public List<Document> get() {
		var paragraphs = this.paragraphTextExtractor.flatten();
		List<Document> documents = new ArrayList<>();
		if (CollectionUtils.isEmpty(paragraphs)) {
			return documents;
		}
		logger.info("Start processing paragraphs from PDF");
		for (int i = 0; i < paragraphs.size(); i++) {
			Paragraph from = paragraphs.get(i);
			Paragraph to = (i + 1 < paragraphs.size()) ? paragraphs.get(i + 1) : from;
			Document document = toDocument(from, to);
			if (document != null && StringUtils.hasText(document.getText())) {
				documents.add(document);
			}
		}
		logger.info("End processing paragraphs from PDF");
		return documents;
	}

	protected @Nullable Document toDocument(Paragraph from, Paragraph to) {

		String docText = this.getTextBetweenParagraphs(from, to);

		if (!StringUtils.hasText(docText)) {
			return null;
		}

		Document document = new Document(docText);
		addMetadata(from, to, document);

		return document;
	}

	protected void addMetadata(Paragraph from, Paragraph to, Document document) {
		document.getMetadata().put(METADATA_TITLE, from.title());
		document.getMetadata().put(METADATA_START_PAGE, from.startPageNumber());
		document.getMetadata().put(METADATA_END_PAGE, from.endPageNumber());
		document.getMetadata().put(METADATA_LEVEL, from.level());
		if (this.resourceFileName != null) {
			document.getMetadata().put(METADATA_FILE_NAME, this.resourceFileName);
		}
	}

	public String getTextBetweenParagraphs(Paragraph fromParagraph, Paragraph toParagraph) {

		if (fromParagraph.startPageNumber() < 1) {
			if (logger.isWarnEnabled()) {
				logger.warn("Skipping paragraph titled '" + fromParagraph.title()
						+ "' because it has an invalid start page number: " + fromParagraph.startPageNumber());
			}
			return "";
		}

		// Page started from index 0, while PDFBOx getPage return them from index 1.
		int startPage = fromParagraph.startPageNumber() - 1;
		int endPage = toParagraph.startPageNumber() - 1;
		boolean endsAtNextParagraph = true;

		if (fromParagraph == toParagraph) {
			// Nothing follows the last paragraph, so it runs to the end of the document.
			endPage = this.document.getNumberOfPages() - 1;
			endsAtNextParagraph = false;
		}
		else if (endPage < startPage) {
			endPage = startPage;
			endsAtNextParagraph = false;
		}

		try {

			StringBuilder sb = new StringBuilder();

			var pdfTextStripper = new PDFLayoutTextStripperByArea();
			pdfTextStripper.setSortByPosition(true);

			for (int pageNumber = startPage; pageNumber <= endPage; pageNumber++) {

				var page = this.document.getPage(pageNumber);

				int x = (int) page.getMediaBox().getLowerLeftX();
				int w = (int) page.getMediaBox().getWidth();
				int y = (pageNumber == startPage) ? distanceFromTop(page, fromParagraph) : 0;
				int bottom = (endsAtNextParagraph && pageNumber == endPage) ? distanceFromTop(page, toParagraph)
						: (int) Math.ceil(page.getCropBox().getHeight());
				int h = Math.max(0, bottom - y);

				pdfTextStripper.addRegion("pdfPageRegion", new Rectangle(x, y, w, h));
				pdfTextStripper.extractRegions(page);
				var text = pdfTextStripper.getTextForRegion("pdfPageRegion");
				if (StringUtils.hasText(text)) {
					sb.append(text);
				}
				pdfTextStripper.removeRegion("pdfPageRegion");

			}

			String text = sb.toString();

			if (StringUtils.hasText(text)) {
				text = this.config.pageExtractedTextFormatter.format(text, startPage);
			}

			return text;
		}
		catch (Exception e) {
			throw new RuntimeException(e);
		}
	}

	/**
	 * Outline positions are measured from the bottom of the page, while the text stripper
	 * measures from the top. A paragraph without a position starts at the top of its
	 * page.
	 */
	private static int distanceFromTop(PDPage page, Paragraph paragraph) {
		if (paragraph.position() <= 0) {
			return 0;
		}
		return Math.max(0, (int) page.getCropBox().getUpperRightY() - paragraph.position());
	}

}
