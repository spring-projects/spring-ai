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

package org.springframework.ai.openai.setup;

import java.net.InetSocketAddress;
import java.net.Proxy;
import java.time.Duration;
import java.util.List;

import com.openai.client.OpenAIClient;
import com.openai.models.ChatModel;
import com.openai.models.chat.completions.ChatCompletionCreateParams;
import io.micrometer.observation.ObservationRegistry;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that a Microsoft Foundry or Azure OpenAI base URL selects
 * {@link OpenAiSetup.ModelProvider#MICROSOFT_FOUNDRY} without the
 * {@code microsoft-foundry} flag, so the API key is sent in the {@code api-key} header.
 * The mock server is used as an HTTP proxy, so the base URL keeps the Azure host name
 * that the detection relies on.
 *
 * @author Victor Colin Amador
 */
public class OpenAiSetupMicrosoftFoundryOrAzureOpenAiUrlTests {

	private static final String CHAT_COMPLETION_RESPONSE = """
			{"id":"chatcmpl-test","object":"chat.completion","created":1700000000,"model":"gpt-4","choices":[{"index":0,"message":{"role":"assistant","content":"Hello"},"finish_reason":"stop"}],"usage":{"prompt_tokens":5,"completion_tokens":1,"total_tokens":6}}
			""";

	@Test
	void apiKeyIsSentInApiKeyHeaderWithoutFlag() throws Exception {
		try (MockWebServer server = new MockWebServer()) {
			server.enqueue(new MockResponse().setResponseCode(200)
				.setHeader("Content-Type", "application/json")
				.setBody(CHAT_COMPLETION_RESPONSE));
			server.start();

			Proxy proxy = new Proxy(Proxy.Type.HTTP, new InetSocketAddress(server.getHostName(), server.getPort()));
			OpenAIClient client = OpenAiSetup.setupSyncClient("http://my-resource.openai.azure.com/openai/v1",
					"test-api-key", null, null, null, null, false, false, "gpt-4", Duration.ofSeconds(10), 0, proxy,
					null, ObservationRegistry.NOOP, null, List.of());

			client.chat()
				.completions()
				.create(ChatCompletionCreateParams.builder().model(ChatModel.GPT_4).addUserMessage("Hi").build());

			RecordedRequest request = server.takeRequest();
			assertThat(request.getRequestLine())
				.isEqualTo("POST http://my-resource.openai.azure.com/openai/v1/chat/completions HTTP/1.1");
			assertThat(request.getHeader("api-key")).isEqualTo("test-api-key");
			assertThat(request.getHeader("Authorization")).isNull();
		}
	}

}
