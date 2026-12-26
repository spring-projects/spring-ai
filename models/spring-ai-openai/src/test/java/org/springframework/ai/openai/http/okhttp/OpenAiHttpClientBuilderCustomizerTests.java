/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.openai.http.okhttp;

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

import org.springframework.ai.openai.setup.OpenAiSetup;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link OpenAiHttpClientBuilderCustomizer}.
 *
 * @author Thomas Vitale
 */
class OpenAiHttpClientBuilderCustomizerTests {

	private static final String CHAT_COMPLETION_RESPONSE = """
			{"id":"chatcmpl-test","object":"chat.completion","created":1700000000,"model":"gpt-4","choices":[{"index":0,"message":{"role":"assistant","content":"Hello"},"finish_reason":"stop"}],"usage":{"prompt_tokens":5,"completion_tokens":1,"total_tokens":6}}
			""";

	@Test
	void userInterceptorRunsAfterNoAuthStripper() throws Exception {
		try (MockWebServer server = new MockWebServer()) {
			server.enqueue(mockChatCompletion());
			server.start();

			OpenAiHttpClientBuilderCustomizer customizer = builder -> builder.interceptor(chain -> chain
				.proceed(chain.request().newBuilder().header("Authorization", "Bearer oauth2-token").build()));

			OpenAIClient client = OpenAiSetup.setupSyncClient(server.url("/v1").toString(), "", null, null, null, null,
					false, false, "gpt-4", Duration.ofSeconds(10), 0, null, null, ObservationRegistry.NOOP, null,
					List.of(customizer));

			client.chat()
				.completions()
				.create(ChatCompletionCreateParams.builder().model(ChatModel.GPT_4).addUserMessage("Hi").build());

			RecordedRequest request = server.takeRequest();
			assertThat(request.getHeader("Authorization"))
				.as("User interceptor sets Authorization after the no-auth stripper, so the bearer token is preserved")
				.isEqualTo("Bearer oauth2-token");
		}
	}

	@Test
	void userInterceptorRunsWithApiKeyAndCanOverrideAuthorization() throws Exception {
		try (MockWebServer server = new MockWebServer()) {
			server.enqueue(mockChatCompletion());
			server.start();

			OpenAiHttpClientBuilderCustomizer customizer = builder -> builder.interceptor(chain -> chain
				.proceed(chain.request().newBuilder().header("Authorization", "Bearer user-override").build()));

			OpenAIClient client = OpenAiSetup.setupSyncClient(server.url("/v1").toString(), "real-api-key", null, null,
					null, null, false, false, "gpt-4", Duration.ofSeconds(10), 0, null, null, ObservationRegistry.NOOP,
					null, List.of(customizer));

			client.chat()
				.completions()
				.create(ChatCompletionCreateParams.builder().model(ChatModel.GPT_4).addUserMessage("Hi").build());

			RecordedRequest request = server.takeRequest();
			assertThat(request.getHeader("Authorization"))
				.as("User interceptor runs last so it can override the SDK-attached API key header")
				.isEqualTo("Bearer user-override");
		}
	}

	private static MockResponse mockChatCompletion() {
		return new MockResponse().setResponseCode(200)
			.setHeader("Content-Type", "application/json")
			.setBody(CHAT_COMPLETION_RESPONSE);
	}

}
