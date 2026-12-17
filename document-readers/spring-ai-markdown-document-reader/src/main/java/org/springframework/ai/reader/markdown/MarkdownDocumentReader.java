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

package org.springframework.ai.reader.markdown;

import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

import org.commonmark.node.AbstractVisitor;
import org.commonmark.node.BlockQuote;
import org.commonmark.node.Code;
import org.commonmark.node.FencedCodeBlock;
import org.commonmark.node.HardLineBreak;
import org.commonmark.node.Heading;
import org.commonmark.node.ListItem;
import org.commonmark.node.Node;
import org.commonmark.node.SoftLineBreak;
import org.commonmark.node.Text;
import org.commonmark.node.ThematicBreak;
import org.commonmark.parser.Parser;

import org.springframework.ai.document.Document;
import org.springframework.ai.document.DocumentReader;
import org.springframework.ai.reader.markdown.config.MarkdownDocumentReaderConfig;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.util.AntPathMatcher;
import org.springframework.util.Assert;

/**
 * Reads the given Markdown resource and groups headers, paragraphs, or text divided by
 * horizontal lines (depending on the
 * {@link MarkdownDocumentReaderConfig#horizontalRuleCreateDocument} configuration) into
 * {@link Document}s.
 *
 * @author Piotr Olaszewski
 * @author Soby Chacko
 */
public class MarkdownDocumentReader implements DocumentReader {

	private static final AntPathMatcher PATH_MATCHER = new AntPathMatcher();

	/**
	 * The resources read by this document reader.
	 */
	private final Resource[] markdownResources;

	/**
	 * Configuration to a parsing process.
	 */
	private final MarkdownDocumentReaderConfig config;

	/**
	 * Markdown parser.
	 */
	private final Parser parser;

	/**
	 * Create a new {@link MarkdownDocumentReader} instance that reads a single resource.
	 * <p>
	 * The location is resolved with a {@link DefaultResourceLoader}, like the other
	 * document readers. Location patterns are not supported: to read all the resources
	 * that match a pattern, resolve them with a {@link ResourcePatternResolver} and use
	 * {@link #MarkdownDocumentReader(List, MarkdownDocumentReaderConfig)}.
	 * @param markdownResource the location of the resource to read
	 * @throws IllegalArgumentException if the location is a pattern
	 */
	public MarkdownDocumentReader(String markdownResource) {
		this(markdownResource, MarkdownDocumentReaderConfig.defaultConfig());
	}

	/**
	 * Create a new {@link MarkdownDocumentReader} instance that reads a single resource.
	 * <p>
	 * The location is resolved with a {@link DefaultResourceLoader}, like the other
	 * document readers. Location patterns are not supported: to read all the resources
	 * that match a pattern, resolve them with a {@link ResourcePatternResolver} and use
	 * {@link #MarkdownDocumentReader(List, MarkdownDocumentReaderConfig)}.
	 * @param markdownResource the location of the resource to read
	 * @param config the configuration to use
	 * @throws IllegalArgumentException if the location is a pattern
	 */
	public MarkdownDocumentReader(String markdownResource, MarkdownDocumentReaderConfig config) {
		this(resolveResource(markdownResource), config);
	}

	/**
	 * Create a new {@link MarkdownDocumentReader} instance using a single
	 * {@link Resource}.
	 * @param markdownResource the resource to read
	 */
	public MarkdownDocumentReader(Resource markdownResource, MarkdownDocumentReaderConfig config) {
		this(List.of(markdownResource), config);
	}

	/**
	 * Create a new {@link MarkdownDocumentReader} instance using already resolved
	 * {@link Resource resources}.
	 * @param markdownResources the resources to read
	 */
	public MarkdownDocumentReader(List<Resource> markdownResources, MarkdownDocumentReaderConfig config) {
		this.markdownResources = markdownResources.toArray(new Resource[0]);
		this.config = config;
		this.parser = Parser.builder().build();
	}

	private static Resource resolveResource(String location) {
		Assert.hasText(location, "markdownResource must not be empty");
		if (isPattern(location)) {
			throw new IllegalArgumentException("Location patterns are not supported: '" + location
					+ "'. Resolve the resources with a ResourcePatternResolver and use "
					+ "MarkdownDocumentReader(List<Resource>, MarkdownDocumentReaderConfig) instead");
		}
		return new DefaultResourceLoader().getResource(location);
	}

	private static boolean isPattern(String location) {
		if (location.startsWith(ResourcePatternResolver.CLASSPATH_ALL_URL_PREFIX)) {
			return true;
		}
		int prefixEnd = 0;
		int colonIndex = location.indexOf(':');
		if (colonIndex > 0 && isSchemePrefix(location, colonIndex)) {
			prefixEnd = colonIndex + 1;
		}
		return PATH_MATCHER.isPattern(location.substring(prefixEnd));
	}

	private static boolean isSchemePrefix(String location, int colonIndex) {
		for (int i = 0; i < colonIndex; i++) {
			char c = location.charAt(i);
			if (c == '/' || c == '\\' || c == '*' || c == '?' || c == '{' || c == '}') {
				return false;
			}
		}
		return true;
	}

	/**
	 * Extracts and returns a list of documents from the resource.
	 * @return List of extracted {@link Document}
	 */
	@Override
	public List<Document> get() {
		List<Document> documents = new ArrayList<>();
		for (Resource markdownResource : this.markdownResources) {
			DocumentVisitor documentVisitor = new DocumentVisitor(this.config);
			try (var input = markdownResource.getInputStream()) {
				Node node = this.parser.parseReader(new InputStreamReader(input));

				node.accept(documentVisitor);
				documents.addAll(documentVisitor.getDocuments());
			}
			catch (IOException e) {
				throw new RuntimeException(e);
			}
		}
		return documents;
	}

	/**
	 * A convenient class for visiting handled nodes in the Markdown document.
	 */
	static class DocumentVisitor extends AbstractVisitor {

		private final List<Document> documents = new ArrayList<>();

		private final List<String> currentParagraphs = new ArrayList<>();

		private final MarkdownDocumentReaderConfig config;

		@SuppressWarnings("NullAway.Init") // visit(Document) happens first in practice
		private Document.Builder currentDocumentBuilder;

		DocumentVisitor(MarkdownDocumentReaderConfig config) {
			this.config = config;
		}

		/**
		 * Visits the document node and initializes the current document builder.
		 */
		@Override
		public void visit(org.commonmark.node.Document document) {
			this.currentDocumentBuilder = Document.builder();
			super.visit(document);
		}

		@Override
		public void visit(Heading heading) {
			buildAndFlush();
			super.visit(heading);
		}

		@Override
		public void visit(ThematicBreak thematicBreak) {
			if (this.config.horizontalRuleCreateDocument) {
				buildAndFlush();
			}
			super.visit(thematicBreak);
		}

		@Override
		public void visit(SoftLineBreak softLineBreak) {
			translateLineBreakToSpace();
			super.visit(softLineBreak);
		}

		@Override
		public void visit(HardLineBreak hardLineBreak) {
			translateLineBreakToSpace();
			super.visit(hardLineBreak);
		}

		@Override
		public void visit(ListItem listItem) {
			translateLineBreakToSpace();
			super.visit(listItem);
		}

		@Override
		public void visit(BlockQuote blockQuote) {
			if (!this.config.includeBlockquote) {
				buildAndFlush();
			}

			translateLineBreakToSpace();
			this.currentDocumentBuilder.metadata("category", "blockquote");
			super.visit(blockQuote);
		}

		@Override
		public void visit(Code code) {
			this.currentParagraphs.add(code.getLiteral());
			this.currentDocumentBuilder.metadata("category", "code_inline");
			super.visit(code);
		}

		@Override
		public void visit(FencedCodeBlock fencedCodeBlock) {
			if (!this.config.includeCodeBlock) {
				buildAndFlush();
			}

			translateLineBreakToSpace();
			this.currentParagraphs.add(fencedCodeBlock.getLiteral());
			this.currentDocumentBuilder.metadata("category", "code_block");
			this.currentDocumentBuilder.metadata("lang", fencedCodeBlock.getInfo());

			buildAndFlush();

			super.visit(fencedCodeBlock);
		}

		@Override
		public void visit(Text text) {
			if (text.getParent() instanceof Heading heading) {
				this.currentDocumentBuilder.metadata("category", "header_%d".formatted(heading.getLevel()))
					.metadata("title", text.getLiteral());
			}
			else {
				this.currentParagraphs.add(text.getLiteral());
			}

			super.visit(text);
		}

		public List<Document> getDocuments() {
			buildAndFlush();

			return this.documents;
		}

		private void buildAndFlush() {
			if (!this.currentParagraphs.isEmpty()) {
				String content = String.join("", this.currentParagraphs);

				Document.Builder builder = this.currentDocumentBuilder.text(content);

				this.config.additionalMetadata.forEach(builder::metadata);

				Document document = builder.build();

				this.documents.add(document);

				this.currentParagraphs.clear();
			}
			this.currentDocumentBuilder = Document.builder();
		}

		private void translateLineBreakToSpace() {
			if (!this.currentParagraphs.isEmpty()) {
				this.currentParagraphs.add(" ");
			}
		}

	}

}
