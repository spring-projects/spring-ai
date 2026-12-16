/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.ollama;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.ai.ollama.api.OllamaChatOptions;
import org.springframework.ai.ollama.api.OllamaModel;
import org.springframework.ai.retry.RetryUtils;
import org.springframework.ai.test.chat.client.advisor.AbstractToolCallConfirmationIT;

/**
 * Tool call confirmation with Ollama. Ollama runs in a container, or locally with
 * {@code OLLAMA_WITH_REUSE=true}, as for the other Ollama integration tests.
 *
 * @author Christian Tzolov
 */
class OllamaToolCallConfirmationIT extends AbstractToolCallConfirmationIT {

	private static final String MODEL = OllamaModel.QWEN_2_5_3B.getName();

	private static OllamaApi ollamaApi;

	@BeforeAll
	static void startOllama() {
		ollamaApi = BaseOllamaIT.initializeOllama(MODEL);
	}

	@AfterAll
	static void stopOllama() {
		BaseOllamaIT.tearDown();
	}

	@Override
	protected ChatModel getChatModel() {
		return OllamaChatModel.builder()
			.ollamaApi(ollamaApi)
			.options(OllamaChatOptions.builder().model(MODEL).temperature(0.0).build())
			.retryTemplate(RetryUtils.DEFAULT_RETRY_TEMPLATE)
			.build();
	}

}
