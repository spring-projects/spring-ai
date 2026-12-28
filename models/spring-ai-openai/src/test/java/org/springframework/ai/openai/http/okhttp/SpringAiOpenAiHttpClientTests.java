/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.openai.http.okhttp;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.SocketPolicy;
import okio.Buffer;
import okio.GzipSink;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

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

	@Test
	void retryOnConnectionFailureIsEnabledByDefault() {
		// OkHttp's transparent recovery from broken/stale pooled connections must stay on
		// so that servers which close idle keep-alive connections (e.g. llama.cpp) do not
		// surface "unexpected end of stream" / EOFException to callers. See gh-6318.
		OkHttpClient client = SpringAiOpenAiHttpClient.builder().build().getOkHttpClient();

		assertThat(client.retryOnConnectionFailure()).isTrue();
	}

	@Test
	void leavesServiceUnavailableRetriesToTheSdk() throws Exception {
		try (MockWebServer server = new MockWebServer()) {
			Buffer body = new Buffer();
			try (GzipSink gzip = new GzipSink(body)) {
				gzip.write(new Buffer().writeUtf8("busy"), 4);
			}
			server.enqueue(new MockResponse().setResponseCode(503)
				.addHeader("Content-Encoding", "gzip")
				.addHeader("Retry-After", "0")
				.addHeader("X-Should-Retry", "false")
				.setBody(body));
			server.enqueue(new MockResponse().setResponseCode(200));
			server.start();

			OkHttpClient client = SpringAiOpenAiHttpClient.builder().build().getOkHttpClient();
			try (Response response = client.newCall(newPost(server.url("/").toString())).execute()) {
				assertThat(server.getRequestCount()).isOne();
				assertThat(response.code()).isEqualTo(503);
				assertThat(response.header("Retry-After")).isEqualTo("0");
				assertThat(response.header("X-Should-Retry")).isEqualTo("false");
				assertThat(response.header("Content-Encoding")).isNull();
				assertThat(response.header("Content-Length")).isNull();
				assertThat(response.body().string()).isEqualTo("busy");
			}
		}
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

	private static Request newPost(String url) {
		return new Request.Builder().url(url).post(RequestBody.create("{}", null)).build();
	}

}
