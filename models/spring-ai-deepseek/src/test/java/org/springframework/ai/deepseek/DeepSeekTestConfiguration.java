/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.deepseek;

import org.springframework.ai.deepseek.api.DeepSeekApi;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.util.StringUtils;

/**
 * @author Geng Rong
 */
@SpringBootConfiguration
public class DeepSeekTestConfiguration {

	@Bean
	public DeepSeekApi deepSeekApi() {
		return DeepSeekApi.builder().apiKey(getApiKey()).build();
	}

	private String getApiKey() {
		String apiKey = System.getenv("DEEPSEEK_API_KEY");
		if (!StringUtils.hasText(apiKey)) {
			throw new IllegalArgumentException(
					"You must provide an API key.  Put it in an environment variable under the name DEEPSEEK_API_KEY");
		}
		return apiKey;
	}

	@Bean
	public DeepSeekChatModel deepSeekChatModel(DeepSeekApi api) {
		return DeepSeekChatModel.builder().deepSeekApi(api).build();
	}

}
