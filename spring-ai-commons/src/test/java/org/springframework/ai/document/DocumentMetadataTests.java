/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.document;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DocumentMetadataTests {

	@Test
	void distanceKey() {
		assertThat(DocumentMetadata.DISTANCE.value()).isEqualTo("distance");
		assertThat(DocumentMetadata.DISTANCE).hasToString("distance");
	}

	@Test
	void contentRefKey() {
		assertThat(DocumentMetadata.CONTENT_REF.value()).isEqualTo("content_ref");
		assertThat(DocumentMetadata.CONTENT_REF).hasToString("content_ref");
	}

}
