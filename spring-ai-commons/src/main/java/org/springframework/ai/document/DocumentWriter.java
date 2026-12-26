/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.document;

import java.util.List;
import java.util.function.Consumer;

/**
 * Write a list of {@link Document} instances.
 *
 * @author Christian Tzolov
 */
public interface DocumentWriter extends Consumer<List<Document>> {

	default void write(List<Document> documents) {
		accept(documents);
	}

}
