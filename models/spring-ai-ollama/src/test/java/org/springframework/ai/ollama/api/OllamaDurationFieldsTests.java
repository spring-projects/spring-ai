/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.ollama.api;

import org.junit.jupiter.api.Test;

import org.springframework.ai.util.JsonHelper;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author Christian Tzolov
 * @since 1.0.0
 */
public class OllamaDurationFieldsTests {

	private static final JsonHelper jsonHelper = new JsonHelper();

	@Test
	public void testDurationFields() {

		var value = jsonHelper.fromJson("""
				{
					"model": "llama3.2",
					"created_at": "2023-08-04T19:22:45.499127Z",
					"response": "",
					"done": true,
					"total_duration": 10706818083,
					"load_duration": 6338219291,
					"prompt_eval_count": 26,
					"prompt_eval_duration": 130079000,
					"eval_count": 259,
					"eval_duration": 4232710000
				}
				""", OllamaApi.ChatResponse.class);

		assertThat(value.getTotalDuration().toNanos()).isEqualTo(10706818083L);
		assertThat(value.getLoadDuration().toNanos()).isEqualTo(6338219291L);
		assertThat(value.getEvalDuration().toNanos()).isEqualTo(4232710000L);
		assertThat(value.getPromptEvalDuration().toNanos()).isEqualTo(130079000L);
	}

}
