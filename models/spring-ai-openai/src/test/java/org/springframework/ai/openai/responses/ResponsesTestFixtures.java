/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.openai.responses;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

import com.openai.core.ObjectMappers;
import com.openai.models.responses.Response;

import org.springframework.core.io.ClassPathResource;

/**
 * Loads recorded {@code /v1/responses} payloads from
 * {@code src/test/resources/responses}.
 *
 * @author Dimitar Proynov
 */
final class ResponsesTestFixtures {

	private ResponsesTestFixtures() {
	}

	static Response response(String fixtureName) {
		try {
			return ObjectMappers.jsonMapper().readValue(json(fixtureName), Response.class);
		}
		catch (Exception ex) {
			throw new IllegalStateException("Could not parse fixture: " + fixtureName, ex);
		}
	}

	static String json(String fixtureName) {
		try {
			return new ClassPathResource("responses/" + fixtureName).getContentAsString(StandardCharsets.UTF_8);
		}
		catch (IOException ex) {
			throw new UncheckedIOException("Missing fixture: " + fixtureName, ex);
		}
	}

}
