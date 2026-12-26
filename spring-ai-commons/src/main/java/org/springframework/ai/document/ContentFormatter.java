/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.document;

/**
 * Converts the Document text and metadata into an AI, prompt-friendly text
 * representation.
 *
 * @author Christian Tzolov
 */
public interface ContentFormatter {

	String format(Document document, MetadataMode mode);

}
