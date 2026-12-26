/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mistralai.ocr;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for the Mistral OCR API.
 *
 * @author Alexandros Pappas
 * @since 1.1.0
 */
@EnabledIfEnvironmentVariable(named = "MISTRAL_AI_API_KEY", matches = ".+")
class MistralOcrApiIT {

	MistralOcrApi mistralOcr = new MistralOcrApi(System.getenv("MISTRAL_AI_API_KEY"));

	@Test
	void ocrTest() {
		String documentUrl = "https://arxiv.org/pdf/2201.04234";
		MistralOcrApi.OCRRequest request = new MistralOcrApi.OCRRequest(
				MistralOcrApi.OCRModel.MISTRAL_OCR_LATEST.getValue(), "test_id",
				new MistralOcrApi.OCRRequest.DocumentURLChunk(documentUrl), List.of(0, 1, 2), true, 5, 50);

		ResponseEntity<MistralOcrApi.OCRResponse> response = this.mistralOcr.ocr(request);

		assertThat(response).isNotNull();
		assertThat(response.getBody()).isNotNull();
		assertThat(response.getBody().pages()).isNotNull();
		assertThat(response.getBody().pages()).isNotEmpty();
		assertThat(response.getBody().pages().get(0).markdown()).isNotEmpty();

		if (request.includeImageBase64() != null && request.includeImageBase64()) {
			assertThat(response.getBody().pages().get(1).images()).isNotNull();
			assertThat(response.getBody().pages().get(1).images().get(0).imageBase64()).isNotNull();
		}
	}

}
