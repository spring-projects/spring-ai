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

package org.springframework.ai.openai.http.okhttp;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import com.openai.core.RequestOptions;
import com.openai.core.http.HttpMethod;
import com.openai.core.http.HttpRequest;
import com.openai.core.http.HttpResponse;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.SocketPolicy;
import org.junit.jupiter.api.Test;
import reactor.core.Disposable;
import reactor.core.publisher.Hooks;

import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

/**
 * Tests for {@link SpringAiOpenAiHttpClient} connection handling.
 *
 * @author Siarhei Dudzin
 */
class SpringAiOpenAiHttpClientTests {

	private static final String CHAT_COMPLETION_RESPONSE = """
			{"id":"chatcmpl-test","object":"chat.completion","created":1780704000,"model":"gpt-5.4",\
			"choices":[{"index":0,"message":{"role":"assistant","content":"Hello"},"finish_reason":"stop"}],\
			"usage":{"prompt_tokens":5,"completion_tokens":1,"total_tokens":6}}""";

	private static final String CHAT_COMPLETION_STREAM_CHUNK = """
			data: {"id":"chatcmpl-test","object":"chat.completion.chunk","created":1780704000,"model":"gpt-5.4",\
			"choices":[{"index":0,"delta":{"role":"assistant","content":"ok"},"finish_reason":null}]}

			""";

	private static final String CHAT_COMPLETION_STREAM_END = """
			data: {"id":"chatcmpl-test","object":"chat.completion.chunk","created":1780704000,"model":"gpt-5.4",\
			"choices":[{"index":0,"delta":{},"finish_reason":"stop"}]}

			data: [DONE]

			""";

	@Test
	void retryOnConnectionFailureIsEnabledByDefault() {
		// OkHttp's transparent recovery from broken/stale pooled connections must stay on
		// so that servers which close idle keep-alive connections (e.g. llama.cpp) do not
		// surface "unexpected end of stream" / EOFException to callers. See gh-6318.
		OkHttpClient client = SpringAiOpenAiHttpClient.builder().build().getOkHttpClient();

		assertThat(client.retryOnConnectionFailure()).isTrue();
	}

	@Test
	void recoversWhenReusedConnectionWasClosedByServer() throws Exception {
		try (MockWebServer server = new MockWebServer()) {
			// First response closes the keep-alive connection, leaving a stale entry in
			// OkHttp's pool; the second request must transparently recover (gh-6318).
			server.enqueue(new MockResponse().setResponseCode(200)
				.setHeader("Content-Type", "application/json")
				.setBody(CHAT_COMPLETION_RESPONSE)
				.setSocketPolicy(SocketPolicy.DISCONNECT_AT_END));
			server.enqueue(new MockResponse().setResponseCode(200)
				.setHeader("Content-Type", "application/json")
				.setBody(CHAT_COMPLETION_RESPONSE));
			server.start();

			OkHttpClient client = SpringAiOpenAiHttpClient.builder().build().getOkHttpClient();

			// Pin to the bound loopback address: "localhost" may resolve to both
			// 127.0.0.1 and ::1, and a retry against the address family MockWebServer is
			// not bound to would fail with a spurious "connection refused".
			String url = "http://127.0.0.1:" + server.getPort() + "/v1/chat/completions";

			try (Response first = client.newCall(newPost(url)).execute()) {
				assertThat(first.code()).isEqualTo(200);
				// Drain the body so the connection is eligible for pooling/reuse.
				first.body().string();
			}

			try (Response second = client.newCall(newPost(url)).execute()) {
				assertThat(second.code()).isEqualTo(200);
			}
		}
	}

	@Test
	void closeFromAnotherThreadEndsAReadInFlight() throws Exception {
		try (MockWebServer server = new MockWebServer()) {
			// A few bytes at a time, so the reading thread is blocked in a read most of
			// the time, as it is between two events of a stream.
			server.enqueue(new MockResponse().setResponseCode(200)
				.setHeader("Content-Type", "text/event-stream")
				.setChunkedBody("data: {}\n\n".repeat(500), 10)
				.throttleBody(10, 500, TimeUnit.MILLISECONDS));
			server.start();

			try (SpringAiOpenAiHttpClient client = SpringAiOpenAiHttpClient.builder().build()) {
				HttpRequest request = HttpRequest.builder()
					.method(HttpMethod.GET)
					.baseUrl(server.url("/").toString())
					.addPathSegment("stream")
					.build();
				HttpResponse response = client.execute(request, RequestOptions.none());
				assertCloseEndsReadInFlight(client, response);
			}
		}
	}

	@Test
	void closeFromAnotherThreadEndsAReadInFlightForExecuteAsync() throws Exception {
		try (MockWebServer server = new MockWebServer()) {
			server.enqueue(new MockResponse().setResponseCode(200)
				.setHeader("Content-Type", "text/event-stream")
				.setChunkedBody("data: {}\n\n".repeat(500), 10)
				.throttleBody(10, 500, TimeUnit.MILLISECONDS));
			server.start();

			try (SpringAiOpenAiHttpClient client = SpringAiOpenAiHttpClient.builder().build()) {
				HttpRequest request = HttpRequest.builder()
					.method(HttpMethod.GET)
					.baseUrl(server.url("/").toString())
					.addPathSegment("stream")
					.build();
				HttpResponse response = client.executeAsync(request, RequestOptions.none()).get(5, TimeUnit.SECONDS);
				assertCloseEndsReadInFlight(client, response);
			}
		}
	}

	@Test
	void closeWithoutAReadInFlightKeepsTheConnectionForReuse() throws Exception {
		try (MockWebServer server = new MockWebServer()) {
			server.enqueue(new MockResponse().setResponseCode(200)
				.setHeader("Content-Type", "application/json")
				.setBody(CHAT_COMPLETION_RESPONSE));
			server.start();

			try (SpringAiOpenAiHttpClient client = SpringAiOpenAiHttpClient.builder().build()) {
				HttpRequest request = HttpRequest.builder()
					.method(HttpMethod.GET)
					.baseUrl(server.url("/").toString())
					.addPathSegment("chat")
					.build();

				try (HttpResponse response = client.execute(request, RequestOptions.none())) {
					assertThat(new String(response.body().readAllBytes(), StandardCharsets.UTF_8))
						.isEqualTo(CHAT_COMPLETION_RESPONSE);
				}

				assertThat(client.getOkHttpClient().connectionPool().idleConnectionCount()).isEqualTo(1);
			}
		}
	}

	@Test
	void readAfterCloseThrowsIOException() throws Exception {
		try (MockWebServer server = new MockWebServer()) {
			server.enqueue(new MockResponse().setResponseCode(200)
				.setHeader("Content-Type", "application/json")
				.setBody(CHAT_COMPLETION_RESPONSE));
			server.start();

			try (SpringAiOpenAiHttpClient client = SpringAiOpenAiHttpClient.builder().build()) {
				HttpRequest request = HttpRequest.builder()
					.method(HttpMethod.GET)
					.baseUrl(server.url("/").toString())
					.addPathSegment("chat")
					.build();

				HttpResponse response = client.execute(request, RequestOptions.none());
				response.close();
				// Closing a second time (via response or body stream) must remain a
				// no-op.
				response.close();

				InputStream body = response.body();
				body.close();
				assertThatThrownBy(body::read).isInstanceOf(IOException.class).hasMessage("closed");
				assertThatThrownBy(() -> body.read(new byte[8], 0, 8)).isInstanceOf(IOException.class)
					.hasMessage("closed");
				assertThatThrownBy(body::available).isInstanceOf(IOException.class).hasMessage("closed");
			}
		}
	}

	@Test
	void streamCancelledWhileReadingReportsNoErrorAndReturnsPromptly() throws Exception {
		try (MockWebServer server = new MockWebServer()) {
			// Trickle SSE chunks slowly so cancellation lands while a read is blocked
			// waiting for the next chunk.
			server.enqueue(new MockResponse().setResponseCode(200)
				.setHeader("Content-Type", "text/event-stream")
				.setChunkedBody(CHAT_COMPLETION_STREAM_CHUNK.repeat(100) + CHAT_COMPLETION_STREAM_END, 256)
				.throttleBody(256, 3, TimeUnit.SECONDS));
			server.start();

			OpenAiChatModel chatModel = OpenAiChatModel.builder()
				.options(OpenAiChatOptions.builder()
					.baseUrl(server.url("/v1").toString())
					.apiKey("test-key")
					.model("gpt-5.4")
					.build())
				.build();

			List<Throwable> errors = new CopyOnWriteArrayList<>();
			CountDownLatch firstResponse = new CountDownLatch(1);
			Hooks.onErrorDropped(errors::add);
			try {
				Disposable subscription = chatModel.stream(new Prompt("hi"))
					.subscribe(response -> firstResponse.countDown(), errors::add);
				assertThat(firstResponse.await(5, TimeUnit.SECONDS)).isTrue();
				// Allow the SDK reader thread to block waiting for the next chunk.
				Thread.sleep(200);

				long startNanos = System.nanoTime();
				subscription.dispose();
				long disposeMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos);

				assertThat(disposeMillis).isLessThan(1500L);
				Thread.sleep(300);
				assertThat(errors).isEmpty();
			}
			finally {
				Hooks.resetOnErrorDropped();
			}
		}
	}

	private static void assertCloseEndsReadInFlight(SpringAiOpenAiHttpClient client, HttpResponse response)
			throws Exception {
		InputStream body = response.body();
		CountDownLatch firstByte = new CountDownLatch(1);
		CompletableFuture<Throwable> readEnded = new CompletableFuture<>();
		Thread reader = new Thread(() -> {
			try {
				while (body.read() != -1) {
					firstByte.countDown();
				}
				readEnded.complete(null);
			}
			catch (Throwable ex) {
				readEnded.complete(ex);
			}
		});
		reader.setDaemon(true);
		reader.start();
		try {
			assertThat(firstByte.await(5, TimeUnit.SECONDS)).isTrue();
			// The first bytes are read by now, and the reader waits for the next ones.
			Thread.sleep(100);

			response.close();

			assertThat(readEnded).succeedsWithin(Duration.ofSeconds(5)).isInstanceOf(IOException.class);
			await()
				.untilAsserted(() -> assertThat(client.getOkHttpClient().connectionPool().connectionCount()).isZero());
		}
		finally {
			response.close();
			reader.join(5000);
		}
	}

	private static Request newPost(String url) {
		return new Request.Builder().url(url).post(RequestBody.create("{}", null)).build();
	}

}
