/*
 * Copyright 2023-present the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.springframework.ai.google.genai;

import java.util.Locale;

import com.google.genai.Client;
import com.google.genai.types.HttpOptions;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.google.genai.common.GoogleGenAiServiceTier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

/**
 * Integration test for Google GenAI with serviceTier priority.
 */
class GoogleGenAiChatPriorityIT {

	@ParameterizedTest
	@ValueSource(strings = { "flex", "standard", "priority" })
	@EnabledIfEnvironmentVariable(named = "GOOGLE_API_KEY", matches = ".+")
	void testPriorityServiceTier(String serviceTier) {
		Client genAiClient = Client.builder()
			.apiKey(System.getenv("GOOGLE_API_KEY"))
			// The SDK defaults to v1, which has no function calling and no preview
			// models.
			.httpOptions(HttpOptions.builder().apiVersion("v1beta").build())
			.build();
		runTest(genAiClient, serviceTier);
	}

	@Disabled("Current Vertex AI backend dont support it yet")
	@ParameterizedTest
	@ValueSource(strings = { "flex", "standard", "priority" })
	@EnabledIfEnvironmentVariable(named = "GOOGLE_CLOUD_PROJECT", matches = ".+")
	@EnabledIfEnvironmentVariable(named = "GOOGLE_CLOUD_LOCATION", matches = ".+")
	void testPriorityServiceTierVertex(String serviceTier) {
		Client genAiClient = Client.builder()
			.project(System.getenv("GOOGLE_CLOUD_PROJECT"))
			.location(System.getenv("GOOGLE_CLOUD_LOCATION"))
			.vertexAI(true)
			.build();
		runTest(genAiClient, serviceTier);
	}

	private void runTest(Client genAiClient, String serviceTier) {
		GoogleGenAiServiceTier tier = GoogleGenAiServiceTier.valueOf(serviceTier.toUpperCase(Locale.ROOT));

		var chatModel = GoogleGenAiChatModel.builder()
			.genAiClient(genAiClient)
			.options(GoogleGenAiChatOptions.builder()
				.model(GoogleGenAiChatModel.ChatModel.GEMINI_3_5_FLASH)
				.serviceTier(tier)
				.build())
			.build();

		try {
			var response = chatModel.call(new Prompt("Explain the importance of service tiers in cloud APIs."));

			assertThat(response).isNotNull();
			assertThat(response.getResult()).isNotNull();
			assertThat(response.getResult().getOutput().getText()).isNotBlank();
		}
		catch (Exception e) {
			fail("Unexpected failure: " + e.getMessage());
		}
	}

}
