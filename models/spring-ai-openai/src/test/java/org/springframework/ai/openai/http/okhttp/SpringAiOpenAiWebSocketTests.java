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
import java.net.ProtocolException;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import com.openai.client.OpenAIClient;
import com.openai.client.OpenAIClientAsync;
import com.openai.core.ClientOptions;
import com.openai.core.RequestOptions;
import com.openai.core.Timeout;
import com.openai.core.http.AsyncResponseConnection;
import com.openai.core.http.HttpMethod;
import com.openai.core.http.HttpRequest;
import com.openai.core.http.ResponseConnection;
import com.openai.core.http.ResponseWebSocketOptions;
import com.openai.core.http.WebSocketClient;
import com.openai.core.http.WebSocketHandshakeException;
import com.openai.core.http.WebSocketWriteNotAttempted;
import com.openai.helpers.RealtimeConnection;
import com.openai.helpers.RealtimeWebSocketOptions;
import com.openai.models.realtime.InputAudioBufferClearEvent;
import com.openai.models.realtime.RealtimeClientEvent;
import com.openai.models.realtime.RealtimeServerEvent;
import com.openai.models.responses.Response;
import com.openai.models.responses.ResponsesClientEvent;
import io.micrometer.observation.ObservationRegistry;
import io.micrometer.observation.tck.TestObservationRegistry;
import io.micrometer.observation.tck.TestObservationRegistryAssert;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import okhttp3.mockwebserver.SocketPolicy;
import okio.ByteString;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout.ThreadMode;

import org.springframework.ai.openai.setup.OpenAiSetup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * WebSocket transport tests for {@link SpringAiOpenAiHttpClient}, verifying end-to-end
 * OpenAI Responses WebSocket and Realtime WebSocket connections, Micrometer
 * observability, customizers, no-auth mode, transport limits, and lifecycle cleanup.
 *
 * @author Sean Sun
 */
@org.junit.jupiter.api.Timeout(value = 30, threadMode = ThreadMode.SEPARATE_THREAD)
class SpringAiOpenAiWebSocketTests {

	@Test
	void responsesWebSocketSyncRoundTripAndMultiTurn() throws Exception {
		BlockingQueue<String> receivedByServer = new LinkedBlockingQueue<>();
		try (MockWebServer server = new MockWebServer()) {
			server.enqueue(new MockResponse().withWebSocketUpgrade(new WebSocketListener() {
				private int turn;

				@Override
				public void onMessage(WebSocket webSocket, String text) {
					receivedByServer.add(text);
					this.turn++;
					String id = "resp_turn_" + this.turn;
					String reply = (this.turn == 1) ? "Hello from turn 1" : "Hello from turn 2";
					webSocket.send(responseEvent("response.created", id, "in_progress", null));
					webSocket.send(responseEvent("response.completed", id, "completed", reply));
				}
			}));
			server.start();

			OpenAIClient client = OpenAiSetup.setupSyncClient(server.url("/v1").toString(), "test-api-key", null, null,
					null, null, false, false, null, Duration.ofSeconds(10), 0, null, null, ObservationRegistry.NOOP,
					null, List.of());
			try {
				ResponseWebSocketOptions wsOptions = ResponseWebSocketOptions.builder()
					.putHeader("X-Client-Context", "spring-ai-test")
					.build();
				try (ResponseConnection connection = client.responses().connect(wsOptions)) {
					connection.send(ResponsesClientEvent.ofResponseCreate(ResponsesClientEvent.ResponseCreate.builder()
						.model("gpt-4o-mini")
						.store(false)
						.input("Hi")
						.build()));
					Response first = connection.finalResponse();
					assertThat(first.id()).isEqualTo("resp_turn_1");
					assertThat(first.output().get(0).asMessage().content().get(0).asOutputText().text())
						.isEqualTo("Hello from turn 1");

					connection.send(ResponsesClientEvent.ofResponseCreate(ResponsesClientEvent.ResponseCreate.builder()
						.model("gpt-4o-mini")
						.store(false)
						.previousResponseId(first.id())
						.input("Follow up")
						.build()));
					Response second = connection.finalResponse();
					assertThat(second.id()).isEqualTo("resp_turn_2");
					assertThat(second.output().get(0).asMessage().content().get(0).asOutputText().text())
						.isEqualTo("Hello from turn 2");
				}

				RecordedRequest upgrade = server.takeRequest(5, TimeUnit.SECONDS);
				assertThat(upgrade).isNotNull();
				assertThat(upgrade.getPath()).isEqualTo("/v1/responses");
				assertThat(upgrade.getHeader("Authorization")).isEqualTo("Bearer test-api-key");
				assertThat(upgrade.getHeader("User-Agent")).isEqualTo("spring-ai-openai");
				assertThat(upgrade.getHeader("X-Client-Context")).isEqualTo("spring-ai-test");
				assertThat(upgrade.getHeader("Sec-WebSocket-Extensions")).isNull();

				String firstPayload = receivedByServer.poll(5, TimeUnit.SECONDS);
				String secondPayload = receivedByServer.poll(5, TimeUnit.SECONDS);
				assertThat(firstPayload).contains("\"type\":\"response.create\"").contains("\"input\":\"Hi\"");
				assertThat(secondPayload).contains("\"previous_response_id\":\"resp_turn_1\"");
			}
			finally {
				client.close();
			}
		}
	}

	@Test
	void responsesWebSocketAsyncRoundTrip() throws Exception {
		try (MockWebServer server = new MockWebServer()) {
			server.enqueue(new MockResponse().withWebSocketUpgrade(new WebSocketListener() {
				@Override
				public void onMessage(WebSocket webSocket, String text) {
					webSocket.send(responseEvent("response.created", "resp_async_1", "in_progress", null));
					webSocket.send(responseEvent("response.completed", "resp_async_1", "completed", "Async ok"));
				}
			}));
			server.start();

			OpenAIClientAsync client = OpenAiSetup.setupAsyncClient(server.url("/v1").toString(), "async-key", null,
					null, null, null, false, false, null, Duration.ofSeconds(10), 0, null, null,
					ObservationRegistry.NOOP, null, List.of());
			try {
				try (AsyncResponseConnection connection = client.responses().connect().get(5, TimeUnit.SECONDS)) {
					connection.send(ResponsesClientEvent.ofResponseCreate(
							ResponsesClientEvent.ResponseCreate.builder().model("gpt-4o-mini").input("Async").build()));
					Response response = connection.finalResponse().get(5, TimeUnit.SECONDS);
					assertThat(response.id()).isEqualTo("resp_async_1");
					assertThat(response.output().get(0).asMessage().content().get(0).asOutputText().text())
						.isEqualTo("Async ok");
				}
			}
			finally {
				client.close();
			}
		}
	}

	@Test
	void realtimeWebSocketRoundTrip() throws Exception {
		BlockingQueue<String> receivedByServer = new LinkedBlockingQueue<>();
		try (MockWebServer server = new MockWebServer()) {
			server.enqueue(new MockResponse().withWebSocketUpgrade(new WebSocketListener() {
				@Override
				public void onMessage(WebSocket webSocket, String text) {
					receivedByServer.add(text);
					webSocket.send("{\"type\":\"input_audio_buffer.cleared\",\"event_id\":\"evt_1\"}");
				}
			}));
			server.start();

			try (SpringAiOpenAiHttpClient httpClient = SpringAiOpenAiHttpClient.builder()
				.timeout(Duration.ofSeconds(10))
				.build()) {
				ClientOptions clientOptions = ClientOptions.builder()
					.httpClient(httpClient)
					.apiKey("realtime-key")
					.baseUrl(server.url("/v1").toString())
					.build();
				RealtimeWebSocketOptions wsOptions = RealtimeWebSocketOptions.builder()
					.putQueryParam("model", "gpt-realtime")
					.build();

				try (RealtimeConnection connection = RealtimeConnection.connect(clientOptions, wsOptions)) {
					connection.send(
							RealtimeClientEvent.ofInputAudioBufferClear(InputAudioBufferClearEvent.builder().build()));
					RealtimeServerEvent event = connection.receive();
					assertThat(event.isInputAudioBufferCleared()).isTrue();
				}

				RecordedRequest upgrade = server.takeRequest(5, TimeUnit.SECONDS);
				assertThat(upgrade).isNotNull();
				assertThat(upgrade.getPath()).isEqualTo("/v1/realtime?model=gpt-realtime");
				assertThat(upgrade.getHeader("Authorization")).isEqualTo("Bearer realtime-key");
				assertThat(receivedByServer.poll(5, TimeUnit.SECONDS))
					.contains("\"type\":\"input_audio_buffer.clear\"");
			}
		}
	}

	@Test
	void webSocketUpgradeWorksWithMicrometerObservationRegistry() throws Exception {
		TestObservationRegistry registry = TestObservationRegistry.create();
		try (MockWebServer server = new MockWebServer()) {
			server.enqueue(new MockResponse().withWebSocketUpgrade(new WebSocketListener() {
				@Override
				public void onMessage(WebSocket webSocket, String text) {
					webSocket.send(responseEvent("response.completed", "resp_obs", "completed", "Observed"));
				}
			}));
			server.start();

			OpenAIClient client = OpenAiSetup.setupSyncClient(server.url("/v1").toString(), "obs-key", null, null, null,
					null, false, false, null, Duration.ofSeconds(10), 0, null, null, registry, null, List.of());
			try (ResponseConnection connection = client.responses().connect()) {
				connection.send(ResponsesClientEvent.ofResponseCreate(
						ResponsesClientEvent.ResponseCreate.builder().model("gpt-4o-mini").input("Observe").build()));
				Response response = connection.finalResponse();
				assertThat(response.id()).isEqualTo("resp_obs");
			}
			finally {
				client.close();
			}

			TestObservationRegistryAssert.assertThat(registry)
				.hasObservationWithNameEqualTo("okhttp.requests")
				.that()
				.hasBeenStarted()
				.hasBeenStopped();
		}
	}

	@Test
	void webSocketNoAuthModeStripsAuthorizationAndRunsCustomizerInterceptor() throws Exception {
		try (MockWebServer server = new MockWebServer()) {
			server.enqueue(new MockResponse().withWebSocketUpgrade(new WebSocketListener() {
			}));
			server.enqueue(new MockResponse().withWebSocketUpgrade(new WebSocketListener() {
			}));
			server.start();

			OpenAIClient noAuthClient = OpenAiSetup.setupSyncClient(server.url("/v1").toString(), "", null, null, null,
					null, false, false, null, Duration.ofSeconds(10), 0, null, null, ObservationRegistry.NOOP, null,
					List.of());
			try (ResponseConnection ignored = noAuthClient.responses().connect()) {
				RecordedRequest firstUpgrade = server.takeRequest(5, TimeUnit.SECONDS);
				assertThat(firstUpgrade).isNotNull();
				assertThat(firstUpgrade.getHeader("Authorization")).isNull();
			}
			finally {
				noAuthClient.close();
			}

			OpenAiHttpClientBuilderCustomizer customizer = builder -> builder
				.interceptor(chain -> chain.proceed(chain.request()
					.newBuilder()
					.header("Authorization", "Bearer custom-oauth2-token")
					.header("X-Tenant", "acme")
					.build()));

			OpenAIClient customizedClient = OpenAiSetup.setupSyncClient(server.url("/v1").toString(), "", null, null,
					null, null, false, false, null, Duration.ofSeconds(10), 0, null, null, ObservationRegistry.NOOP,
					null, List.of(customizer));
			try (ResponseConnection ignored = customizedClient.responses().connect()) {
				RecordedRequest secondUpgrade = server.takeRequest(5, TimeUnit.SECONDS);
				assertThat(secondUpgrade).isNotNull();
				assertThat(secondUpgrade.getHeader("Authorization")).isEqualTo("Bearer custom-oauth2-token");
				assertThat(secondUpgrade.getHeader("X-Tenant")).isEqualTo("acme");
			}
			finally {
				customizedClient.close();
			}
		}
	}

	@Test
	void webSocketRejectsCrossOriginRedirectWithoutLeakingAuthorization() throws Exception {
		try (MockWebServer target = new MockWebServer(); MockWebServer source = new MockWebServer()) {
			target.enqueue(new MockResponse().setResponseCode(400));
			target.start();

			source.enqueue(new MockResponse().setResponseCode(307).addHeader("Location", target.url("/v1/responses")));
			source.start();

			OpenAIClient client = OpenAiSetup.setupSyncClient(source.url("/v1").toString(), "secret-key", null, null,
					null, null, false, false, null, Duration.ofSeconds(10), 0, null, null, ObservationRegistry.NOOP,
					null, List.of());
			try {
				assertThatThrownBy(() -> client.responses().connect()).isInstanceOf(WebSocketHandshakeException.class)
					.satisfies(error -> assertThat(((WebSocketHandshakeException) error).statusCode()).isEqualTo(307));

				assertThat(source.getRequestCount()).isEqualTo(1);
				assertThat(target.getRequestCount()).isZero();
			}
			finally {
				client.close();
			}
		}
	}

	@Test
	void webSocketRejectsServerNegotiatedExtensions() throws Exception {
		try (MockWebServer server = new MockWebServer()) {
			server.enqueue(new MockResponse().addHeader("Sec-WebSocket-Extensions", "permessage-deflate")
				.withWebSocketUpgrade(new WebSocketListener() {
				}));
			server.start();

			try (SpringAiOpenAiHttpClient httpClient = SpringAiOpenAiHttpClient.builder()
				.timeout(Duration.ofSeconds(5))
				.build()) {
				HttpRequest request = HttpRequest.builder()
					.method(HttpMethod.GET)
					.baseUrl(server.url("/v1/responses").toString())
					.build();
				CompletableFuture<WebSocketClient.Connection> future = httpClient.connectWebSocket(request,
						RequestOptions.none(), 65536, noopListener());
				assertThatThrownBy(() -> future.get(5, TimeUnit.SECONDS)).isInstanceOf(ExecutionException.class)
					.hasCauseInstanceOf(IOException.class)
					.hasRootCauseInstanceOf(ProtocolException.class)
					.hasRootCauseMessage("WebSocket extensions are disabled");
			}
		}
	}

	@Test
	void webSocketRejectsCallerSuppliedExtensionsHeader() {
		try (SpringAiOpenAiHttpClient httpClient = SpringAiOpenAiHttpClient.builder().build()) {
			HttpRequest request = HttpRequest.builder()
				.method(HttpMethod.GET)
				.baseUrl("https://example.invalid/v1/responses")
				.putHeader("Sec-WebSocket-Extensions", "permessage-deflate")
				.build();
			assertThatThrownBy(() -> httpClient.connectWebSocket(request, RequestOptions.none(), 65536, noopListener()))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("Sec-WebSocket-Extensions");
		}
	}

	@Test
	void webSocketRejectsChallengeProxyAuthenticator() {
		try (SpringAiOpenAiHttpClient httpClient = SpringAiOpenAiHttpClient.builder()
			.proxyAuthenticator((proxy, req, resp) -> Optional.empty())
			.build()) {
			HttpRequest request = HttpRequest.builder()
				.method(HttpMethod.GET)
				.baseUrl("https://example.invalid/v1/responses")
				.build();
			assertThatThrownBy(() -> httpClient.connectWebSocket(request, RequestOptions.none(), 65536, noopListener()))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("challenge authenticators");
		}
	}

	@Test
	void webSocketEnforcesMaxMessageBytesAndRejectsEmptyOrBinaryMessages() throws Exception {
		CompletableFuture<WebSocket> serverSocket = new CompletableFuture<>();
		try (MockWebServer server = new MockWebServer()) {
			server.enqueue(new MockResponse().withWebSocketUpgrade(new WebSocketListener() {
				@Override
				public void onOpen(WebSocket webSocket, okhttp3.Response response) {
					serverSocket.complete(webSocket);
				}
			}));
			server.enqueue(new MockResponse().withWebSocketUpgrade(new WebSocketListener() {
				@Override
				public void onOpen(WebSocket webSocket, okhttp3.Response response) {
					webSocket.send(ByteString.encodeUtf8("binary"));
				}
			}));
			server.start();

			try (SpringAiOpenAiHttpClient httpClient = SpringAiOpenAiHttpClient.builder()
				.timeout(Duration.ofSeconds(5))
				.build()) {
				HttpRequest request = HttpRequest.builder()
					.method(HttpMethod.GET)
					.baseUrl(server.url("/v1/responses").toString())
					.build();

				AtomicReference<@Nullable Throwable> receiveFailure = new AtomicReference<>();
				CountDownLatch failureLatch = new CountDownLatch(1);
				WebSocketClient.Connection connection = httpClient
					.connectWebSocket(request, RequestOptions.none(), 16, new WebSocketClient.Listener() {
						@Override
						public void onMessage(String text) {
						}

						@Override
						public void onClosed(int code) {
						}

						@Override
						public void onFailure(Throwable error) {
							receiveFailure.set(error);
							failureLatch.countDown();
						}
					})
					.get(5, TimeUnit.SECONDS);

				try {
					assertThatThrownBy(() -> connection.send(""))
						.isInstanceOf(WebSocketWriteNotAttempted.Message.class);
					assertThatThrownBy(() -> connection.send("0123456789abcdefX"))
						.isInstanceOf(WebSocketWriteNotAttempted.Message.class)
						.hasMessageContaining("maxMessageBytes");

					serverSocket.get(5, TimeUnit.SECONDS).send("0123456789abcdefX");
					assertThat(failureLatch.await(5, TimeUnit.SECONDS)).isTrue();
					assertThat(receiveFailure.get()).isInstanceOf(ProtocolException.class)
						.hasMessageContaining("maxMessageBytes");
				}
				finally {
					connection.close();
				}

				AtomicReference<@Nullable Throwable> binaryFailure = new AtomicReference<>();
				CountDownLatch binaryLatch = new CountDownLatch(1);
				WebSocketClient.Connection binaryConn = httpClient
					.connectWebSocket(request, RequestOptions.none(), 1024, new WebSocketClient.Listener() {
						@Override
						public void onMessage(String text) {
						}

						@Override
						public void onClosed(int code) {
						}

						@Override
						public void onFailure(Throwable error) {
							binaryFailure.set(error);
							binaryLatch.countDown();
						}
					})
					.get(5, TimeUnit.SECONDS);
				try {
					assertThat(binaryLatch.await(5, TimeUnit.SECONDS)).isTrue();
					assertThat(binaryFailure.get()).isInstanceOf(ProtocolException.class)
						.hasMessageContaining("binary");
				}
				finally {
					binaryConn.close();
				}
			}
		}
	}

	@Test
	void webSocketSurfacesHandshakeHttpErrorCode() throws Exception {
		try (MockWebServer server = new MockWebServer()) {
			server.enqueue(new MockResponse().setResponseCode(401).setBody("Unauthorized"));
			server.start();

			OpenAIClient client = OpenAiSetup.setupSyncClient(server.url("/v1").toString(), "bad-key", null, null, null,
					null, false, false, null, Duration.ofSeconds(5), 0, null, null, ObservationRegistry.NOOP, null,
					List.of());
			try {
				assertThatThrownBy(() -> client.responses().connect()).isInstanceOf(WebSocketHandshakeException.class)
					.satisfies(error -> assertThat(((WebSocketHandshakeException) error).statusCode()).isEqualTo(401));
			}
			finally {
				client.close();
			}
		}
	}

	@Test
	void webSocketHandshakeTimeoutFailsAndCancels() throws Exception {
		try (MockWebServer server = new MockWebServer()) {
			server.enqueue(new MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE));
			server.start();

			try (SpringAiOpenAiHttpClient httpClient = SpringAiOpenAiHttpClient.builder()
				.timeout(Duration.ofSeconds(10))
				.build()) {
				HttpRequest request = HttpRequest.builder()
					.method(HttpMethod.GET)
					.baseUrl(server.url("/v1/responses").toString())
					.build();
				RequestOptions shortTimeout = RequestOptions.builder()
					.timeout(Timeout.builder().connect(Duration.ofMillis(200)).request(Duration.ofMillis(200)).build())
					.build();
				CompletableFuture<WebSocketClient.Connection> future = httpClient.connectWebSocket(request,
						shortTimeout, 65536, noopListener());
				assertThatThrownBy(() -> future.get(5, TimeUnit.SECONDS)).isInstanceOf(ExecutionException.class)
					.hasCauseInstanceOf(IOException.class)
					.hasMessageContaining("timed out");
			}
		}
	}

	@Test
	void clientCloseClosesActiveWebSocketsAndRejectsFurtherConnects() throws Exception {
		CountDownLatch serverObservedTermination = new CountDownLatch(1);
		CountDownLatch clientObservedClose = new CountDownLatch(1);
		try (MockWebServer server = new MockWebServer()) {
			server.enqueue(new MockResponse().withWebSocketUpgrade(new WebSocketListener() {
				@Override
				public void onClosed(WebSocket webSocket, int code, String reason) {
					serverObservedTermination.countDown();
				}

				@Override
				public void onFailure(WebSocket webSocket, Throwable t, okhttp3.@Nullable Response response) {
					serverObservedTermination.countDown();
				}
			}));
			server.start();

			SpringAiOpenAiHttpClient httpClient = SpringAiOpenAiHttpClient.builder()
				.timeout(Duration.ofSeconds(5))
				.build();
			HttpRequest request = HttpRequest.builder()
				.method(HttpMethod.GET)
				.baseUrl(server.url("/v1/responses").toString())
				.build();

			WebSocketClient.Connection connection = httpClient
				.connectWebSocket(request, RequestOptions.none(), 65536, new WebSocketClient.Listener() {
					@Override
					public void onMessage(String text) {
					}

					@Override
					public void onClosed(int code) {
						clientObservedClose.countDown();
					}

					@Override
					public void onFailure(Throwable error) {
					}
				})
				.get(5, TimeUnit.SECONDS);

			httpClient.close();

			assertThat(clientObservedClose.await(5, TimeUnit.SECONDS)).isTrue();
			assertThat(serverObservedTermination.await(5, TimeUnit.SECONDS)).isTrue();
			assertThatThrownBy(() -> connection.send("{\"type\":\"response.create\"}"))
				.isInstanceOf(WebSocketWriteNotAttempted.Closed.class);
			assertThatThrownBy(() -> httpClient.connectWebSocket(request, RequestOptions.none(), 65536, noopListener()))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("Client is closed");
		}
	}

	@Test
	void webSocketWritableConnectionPeerCloseAndRequestTimeoutHeaders() throws Exception {
		CountDownLatch peerClosedLatch = new CountDownLatch(1);
		AtomicReference<@Nullable Integer> closedCode = new AtomicReference<>();
		try (MockWebServer server = new MockWebServer()) {
			server.enqueue(new MockResponse().withWebSocketUpgrade(new WebSocketListener() {
				@Override
				public void onMessage(WebSocket webSocket, String text) {
					webSocket.close(1000, "done");
				}
			}));
			server.start();

			try (SpringAiOpenAiHttpClient httpClient = SpringAiOpenAiHttpClient.builder()
				.timeout(Duration.ofSeconds(30))
				.build()) {
				HttpRequest request = HttpRequest.builder()
					.method(HttpMethod.GET)
					.baseUrl(server.url("/v1/responses").toString())
					.build();
				RequestOptions perRequestTimeout = RequestOptions.builder()
					.timeout(Timeout.builder()
						.connect(Duration.ofSeconds(5))
						.read(Duration.ofSeconds(12))
						.request(Duration.ofSeconds(15))
						.build())
					.build();

				WebSocketClient.Connection connection = httpClient
					.connectWebSocket(request, perRequestTimeout, 65536, new WebSocketClient.Listener() {
						@Override
						public void onMessage(String text) {
						}

						@Override
						public void onClosed(int code) {
							closedCode.set(code);
							peerClosedLatch.countDown();
						}

						@Override
						public void onFailure(Throwable error) {
						}
					})
					.get(5, TimeUnit.SECONDS);

				assertThat(connection).isInstanceOf(WebSocketClient.WritableConnection.class);
				WebSocketClient.WritableConnection writable = (WebSocketClient.WritableConnection) connection;
				assertThatThrownBy(() -> writable.awaitWritable(Duration.ZERO))
					.isInstanceOf(IllegalArgumentException.class);
				writable.awaitWritable(Duration.ofSeconds(1));

				RecordedRequest upgrade = server.takeRequest(5, TimeUnit.SECONDS);
				assertThat(upgrade).isNotNull();
				assertThat(upgrade.getHeader("X-Stainless-Read-Timeout")).isEqualTo("12");
				assertThat(upgrade.getHeader("X-Stainless-Timeout")).isEqualTo("15");

				connection.send("{\"type\":\"ping\"}");
				assertThat(peerClosedLatch.await(5, TimeUnit.SECONDS)).isTrue();
				assertThat(closedCode.get()).isEqualTo(1000);
				assertThatThrownBy(() -> writable.awaitWritable(Duration.ofSeconds(1)))
					.isInstanceOf(WebSocketWriteNotAttempted.Closed.class);
			}
		}
	}

	@Test
	void webSocketCancelingOpeningFutureReleasesSocket() throws Exception {
		try (MockWebServer server = new MockWebServer()) {
			server.enqueue(new MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE));
			server.start();

			try (SpringAiOpenAiHttpClient httpClient = SpringAiOpenAiHttpClient.builder()
				.timeout(Duration.ofSeconds(10))
				.build()) {
				HttpRequest request = HttpRequest.builder()
					.method(HttpMethod.GET)
					.baseUrl(server.url("/v1/responses").toString())
					.build();
				CompletableFuture<WebSocketClient.Connection> opening = httpClient.connectWebSocket(request,
						RequestOptions.none(), 65536, noopListener());
				assertThat(opening.cancel(true)).isTrue();
				assertThat(opening).isCancelled();
			}
		}
	}

	private static WebSocketClient.Listener noopListener() {
		return new WebSocketClient.Listener() {
			@Override
			public void onMessage(String text) {
			}

			@Override
			public void onClosed(int code) {
			}

			@Override
			public void onFailure(Throwable error) {
			}
		};
	}

	private static String responseEvent(String type, String responseId, String status, @Nullable String outputText) {
		String output = (outputText == null) ? "[]"
				: "[{\"id\":\"msg_1\",\"type\":\"message\",\"role\":\"assistant\",\"status\":\"completed\","
						+ "\"content\":[{\"type\":\"output_text\",\"text\":\"" + outputText
						+ "\",\"annotations\":[]}]}]";
		return "{\"type\":\"" + type + "\",\"sequence_number\":1,\"response\":{\"id\":\"" + responseId
				+ "\",\"created_at\":0,\"object\":\"response\",\"model\":\"gpt-4o-mini\",\"output\":" + output
				+ ",\"parallel_tool_calls\":false,\"tool_choice\":\"auto\",\"tools\":[],\"status\":\"" + status
				+ "\"}}";
	}

}
