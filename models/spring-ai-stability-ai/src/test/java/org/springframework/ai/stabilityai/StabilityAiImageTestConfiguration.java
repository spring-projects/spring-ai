/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.stabilityai;

import org.springframework.ai.stabilityai.api.StabilityAiApi;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.util.StringUtils;

@SpringBootConfiguration
public class StabilityAiImageTestConfiguration {

	@Bean
	public StabilityAiApi stabilityAiApi() {
		return new StabilityAiApi(getApiKey());
	}

	@Bean
	StabilityAiImageModel stabilityAiImageModel(StabilityAiApi stabilityAiApi) {
		return new StabilityAiImageModel(stabilityAiApi);
	}

	private String getApiKey() {
		String apiKey = System.getenv("STABILITYAI_API_KEY");
		if (!StringUtils.hasText(apiKey)) {
			throw new IllegalArgumentException(
					"You must provide an API key.  Put it in an environment variable under the name STABILITYAI_API_KEY");
		}
		return apiKey;
	}

}
