/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.mistralai.autoconfigure;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import org.springframework.ai.mistralai.ocr.MistralOcrApi;
import org.springframework.ai.retry.autoconfigure.SpringAiRetryAutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.restclient.autoconfigure.RestClientAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration Tests for {@link MistralAiOcrAutoConfiguration}.
 *
 * <p>
 * These tests require the {@code MISTRAL_AI_API_KEY} environment variable to be set. They
 * verify that the {@link MistralOcrApi} bean is correctly configured and can interact
 * with the Mistral AI OCR API
 * </p>
 *
 * @author Alexandros Pappas
 * @author Issam El-atif
 * @since 1.1.0
 */
@EnabledIfEnvironmentVariable(named = MistralAiOcrAutoConfigurationIT.ENV_VAR_NAME, matches = ".+")
class MistralAiOcrAutoConfigurationIT {

	static final String ENV_VAR_NAME = "MISTRAL_AI_API_KEY";

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withPropertyValues("spring.ai.mistralai.api-key=" + System.getenv(ENV_VAR_NAME))
		.withConfiguration(AutoConfigurations.of(MistralAiOcrAutoConfiguration.class, RestClientAutoConfiguration.class,
				SpringAiRetryAutoConfiguration.class));

	@Test
	void ocrExtractionWithPublicUrl() {
		this.contextRunner.run(context -> {

			MistralOcrApi mistralOcrApi = context.getBean(MistralOcrApi.class);
			assertThat(mistralOcrApi).isNotNull();

			String documentUrl = "https://arxiv.org/pdf/2201.04234";
			MistralOcrApi.OCRRequest request = new MistralOcrApi.OCRRequest(
					MistralOcrApi.OCRModel.MISTRAL_OCR_LATEST.getValue(), "test_id",
					new MistralOcrApi.OCRRequest.DocumentURLChunk(documentUrl), List.of(0, 1), true, 2, 50);

			ResponseEntity<MistralOcrApi.OCRResponse> response = mistralOcrApi.ocr(request);

			assertThat(response).isNotNull();
			assertThat(response.getBody()).isNotNull();
			assertThat(response.getBody().pages()).isNotNull();
			assertThat(response.getBody().pages()).isNotEmpty();
			assertThat(response.getBody().pages().get(0).markdown()).isNotEmpty();

			if (request.includeImageBase64() != null && request.includeImageBase64()) {
				assertThat(response.getBody().pages().get(1).images()).isNotNull();
				assertThat(response.getBody().pages().get(1).images().get(0).imageBase64()).isNotNull();
			}

		});
	}

}
