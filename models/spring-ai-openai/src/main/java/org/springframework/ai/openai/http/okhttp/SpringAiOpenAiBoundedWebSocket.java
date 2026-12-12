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
import java.net.Proxy;
import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import com.openai.core.RequestOptions;
import com.openai.core.Timeout;
import com.openai.core.http.WebSocketClient;
import com.openai.core.http.WebSocketHandshakeException;
import com.openai.core.http.WebSocketWriteNotAttempted;
import okhttp3.Authenticator;
import okhttp3.Dispatcher;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;
import okio.ByteString;
import okio.Utf8;
import org.jspecify.annotations.Nullable;

/**
 * Bounded OkHttp WebSocket transport adapter used by {@link SpringAiOpenAiHttpClient}.
 * Inherits the client's transport policy (application interceptors, TLS, proxy, ping
 * interval) while isolating WebSocket reader lifetime on a per-socket daemon dispatcher,
 * disabling redirects and compression extensions, enforcing message-size and single-slot
 * write bounds, and bounding handshake and peer-close waits.
 *
 * <p>
 * <b>Attribution:</b> this class is a Java port of {@code BoundedWebSocket} from
 * {@code openai-java-client-okhttp} (Apache License 2.0, authored by OpenAI).
 *
 * @author Sean Sun
 * @since 2.1.1
 */
final class SpringAiOpenAiBoundedWebSocket {

	// OkHttp's fixed outgoing queue budget also applies to a single complete message.
	private static final int MAX_SEND_BYTES = 16 * 1024 * 1024;

	private static final long WRITABLE_POLL_NANOS = TimeUnit.MILLISECONDS.toNanos(10);

	private static final ScheduledThreadPoolExecutor TIMER = createTimer();

	private SpringAiOpenAiBoundedWebSocket() {
	}

	static CompletableFuture<WebSocketClient.Connection> connect(OkHttpClient client, Request request,
			RequestOptions options, int maxMessageBytes, WebSocketClient.Listener listener) {
		Objects.requireNonNull(client, "client");
		Objects.requireNonNull(request, "request");
		Objects.requireNonNull(options, "options");
		Objects.requireNonNull(listener, "listener");

		if (request.header("Sec-WebSocket-Extensions") != null) {
			throw new IllegalArgumentException("Sec-WebSocket-Extensions is managed by OkHttp and cannot be supplied");
		}
		// OkHttp skips network interceptors for upgrades; never silently bypass a
		// caller's network-level policy.
		if (!client.networkInterceptors().isEmpty()) {
			throw new IllegalArgumentException("WebSockets do not support OkHttp network interceptors");
		}
		if (client.authenticator() != Authenticator.NONE || client.proxyAuthenticator() != Authenticator.NONE) {
			throw new IllegalArgumentException("WebSockets do not support OkHttp challenge authenticators");
		}

		Timeout optionTimeout = options.getTimeout();
		Duration connectDuration = (optionTimeout != null) ? optionTimeout.connect()
				: Duration.ofMillis(client.connectTimeoutMillis());
		Duration writeDuration = (optionTimeout != null) ? optionTimeout.write()
				: Duration.ofMillis(client.writeTimeoutMillis());
		Duration readDuration = (optionTimeout != null) ? optionTimeout.read()
				: Duration.ofMillis(client.readTimeoutMillis());
		Duration requestDuration = (optionTimeout != null) ? optionTimeout.request()
				: Duration.ofMillis(client.callTimeoutMillis());

		if (connectDuration.isNegative() || writeDuration.isNegative() || readDuration.isNegative()
				|| requestDuration.isNegative()) {
			throw new IllegalArgumentException("Timeouts must be nonnegative");
		}

		int connectTimeoutMillis = toOkHttpMillis(connectDuration);
		int writeTimeoutMillis = toOkHttpMillis(writeDuration);
		Long deadlineMillis = computeDeadlineMillis(connectDuration, requestDuration);

		// A native WebSocket occupies its dispatcher until its reader exits. Keep that
		// lifetime off the HTTP dispatcher, including any caller-supplied bounded
		// executor.
		Dispatcher dispatcher = new Dispatcher(Executors.newCachedThreadPool(runnable -> {
			Thread thread = new Thread(runnable, "spring-ai-openai-websocket");
			thread.setDaemon(true);
			return thread;
		}));

		OkHttpClient transport = client.newBuilder()
			.dispatcher(dispatcher)
			.followRedirects(false)
			.followSslRedirects(false)
			.retryOnConnectionFailure(false)
			.connectTimeout(connectTimeoutMillis, TimeUnit.MILLISECONDS)
			.writeTimeout(writeTimeoutMillis, TimeUnit.MILLISECONDS)
			.readTimeout(readDuration)
			.callTimeout(0, TimeUnit.MILLISECONDS)
			// Disable compression before the native reader can inflate a message.
			.addInterceptor(chain -> {
				Request.Builder sanitized = chain.request().newBuilder().removeHeader("Sec-WebSocket-Extensions");
				Proxy proxy = client.proxy();
				// These routes cannot use a proxy-only origin header. Leave dynamic
				// plaintext routing to the native client.
				if (chain.request().url().isHttps() || (proxy != null && proxy.type() != Proxy.Type.HTTP)) {
					sanitized.removeHeader("Proxy-Authorization");
				}
				Response response = chain.proceed(sanitized.build());
				if (response.code() == 101 && !response.headers("Sec-WebSocket-Extensions").isEmpty()) {
					chain.call().cancel();
					response.close();
					throw new ProtocolException("WebSocket extensions are disabled");
				}
				return response;
			})
			.build();

		Session session = new Session(dispatcher, maxMessageBytes, listener);
		return session.open(transport, request, deadlineMillis);
	}

	private static int toOkHttpMillis(Duration duration) {
		if (duration.isZero()) {
			return 0;
		}
		long millis = duration.toMillis();
		if (millis < 1L) {
			return 1;
		}
		if (millis > Integer.MAX_VALUE) {
			return Integer.MAX_VALUE;
		}
		return (int) millis;
	}

	private static @Nullable Long computeDeadlineMillis(Duration connectDuration, Duration requestDuration) {
		Long connectMillis = connectDuration.isZero() ? null : Math.max(1L, connectDuration.toMillis());
		Long requestMillis = requestDuration.isZero() ? null : Math.max(1L, requestDuration.toMillis());
		if (connectMillis == null) {
			return requestMillis;
		}
		if (requestMillis == null) {
			return connectMillis;
		}
		return Math.min(connectMillis, requestMillis);
	}

	private static ScheduledThreadPoolExecutor createTimer() {
		ScheduledThreadPoolExecutor executor = new ScheduledThreadPoolExecutor(1, runnable -> {
			Thread thread = new Thread(runnable, "spring-ai-openai-websocket-timeouts");
			thread.setDaemon(true);
			return thread;
		});
		executor.setRemoveOnCancelPolicy(true);
		return executor;
	}

	private static final class Session {

		private final Dispatcher dispatcher;

		private final int maxMessageBytes;

		private final WebSocketClient.Listener listener;

		private final CompletableFuture<WebSocketClient.Connection> result = new CompletableFuture<>();

		private final AtomicBoolean ended = new AtomicBoolean();

		private final AtomicBoolean openingClaimed = new AtomicBoolean();

		private final AtomicReference<@Nullable WebSocket> nativeSocket = new AtomicReference<>();

		private final AtomicReference<@Nullable ScheduledFuture<?>> closeDeadline = new AtomicReference<>();

		private final Object callbacksLock = new Object();

		private Session(Dispatcher dispatcher, int maxMessageBytes, WebSocketClient.Listener listener) {
			this.dispatcher = dispatcher;
			this.maxMessageBytes = maxMessageBytes;
			this.listener = listener;
		}

		private CompletableFuture<WebSocketClient.Connection> open(OkHttpClient transport, Request request,
				@Nullable Long deadlineMillis) {
			ScheduledFuture<?> deadline = (deadlineMillis != null) ? TIMER.schedule(() -> {
				// Claim the timeout before dispatching completion. A synchronous
				// future continuation must not occupy the shared deadline timer.
				boolean timedOut;
				synchronized (this.dispatcher) {
					if (this.openingClaimed.compareAndSet(false, true) && this.ended.compareAndSet(false, true)) {
						this.dispatcher.executorService()
							.execute(() -> this.result
								.completeExceptionally(new IOException("WebSocket handshake timed out")));
						timedOut = true;
					}
					else {
						timedOut = false;
					}
				}
				if (timedOut) {
					stop(null);
				}
			}, deadlineMillis, TimeUnit.MILLISECONDS) : null;

			this.result.whenComplete((unused, error) -> {
				if (deadline != null) {
					deadline.cancel(false);
				}
				if (error != null) {
					stop(null);
				}
			});

			WebSocket socket;
			try {
				socket = transport.newWebSocket(request, new SocketListener());
			}
			catch (RuntimeException error) {
				stop(null);
				this.result.completeExceptionally(error);
				throw error;
			}
			this.nativeSocket.set(socket);
			if (this.ended.get()) {
				socket.cancel();
			}
			return this.result;
		}

		private void stop(@Nullable Integer notifyClosed) {
			this.ended.set(true);
			ScheduledFuture<?> pendingClose = this.closeDeadline.getAndSet(null);
			if (pendingClose != null) {
				pendingClose.cancel(false);
			}
			try {
				WebSocket socket = this.nativeSocket.get();
				if (socket != null) {
					socket.cancel();
				}
			}
			finally {
				synchronized (this.dispatcher) {
					try {
						if (notifyClosed != null) {
							int code = notifyClosed;
							this.dispatcher.executorService().execute(() -> {
								synchronized (this.callbacksLock) {
									this.listener.onClosed(code);
								}
							});
						}
					}
					finally {
						this.dispatcher.executorService().shutdown();
					}
				}
			}
		}

		private void fail(Throwable error) {
			synchronized (this.callbacksLock) {
				if (this.ended.compareAndSet(false, true)) {
					stop(null);
					this.result.completeExceptionally(error);
					this.listener.onFailure(error);
				}
			}
		}

		private final class SocketListener extends WebSocketListener {

			@Override
			public void onOpen(WebSocket webSocket, Response response) {
				Session.this.nativeSocket.set(webSocket);
				if (!Session.this.openingClaimed.compareAndSet(false, true)) {
					webSocket.cancel();
					return;
				}
				WebSocketClient.WritableConnection connection = new WritableWebSocketConnection(webSocket);
				if (Session.this.ended.get() || !Session.this.result.complete(connection)) {
					connection.close();
				}
				if (Session.this.ended.get()) {
					webSocket.cancel();
				}
			}

			@Override
			public void onMessage(WebSocket webSocket, String text) {
				synchronized (Session.this.callbacksLock) {
					if (Session.this.ended.get()) {
						return;
					}
					if (Utf8.size(text) > Session.this.maxMessageBytes) {
						fail(new ProtocolException("WebSocket message exceeds maxMessageBytes"));
					}
					else {
						Session.this.listener.onMessage(text);
					}
				}
			}

			@Override
			public void onMessage(WebSocket webSocket, ByteString bytes) {
				fail(new ProtocolException("Unexpected binary WebSocket message"));
			}

			@Override
			public void onClosing(WebSocket webSocket, int code, String reason) {
				synchronized (Session.this.callbacksLock) {
					if (!Session.this.ended.get()) {
						// Native close timeout starts after earlier writes drain. Bound
						// the reply even when an application write is blocked.
						Session.this.closeDeadline.set(TIMER.schedule(() -> {
							if (Session.this.ended.compareAndSet(false, true)) {
								stop(code);
							}
						}, 1, TimeUnit.SECONDS));
						// A peer may omit its status; reserved code 1005 cannot be sent.
						webSocket.close(code == 1005 ? 1000 : code, null);
					}
				}
			}

			@Override
			public void onClosed(WebSocket webSocket, int code, String reason) {
				if (Session.this.ended.compareAndSet(false, true)) {
					stop(code);
				}
			}

			@Override
			public void onFailure(WebSocket webSocket, Throwable error, @Nullable Response response) {
				fail((response != null) ? new WebSocketHandshakeException(response.code())
						: new IOException("WebSocket transport failed", error));
			}

		}

		private final class WritableWebSocketConnection implements WebSocketClient.WritableConnection {

			private final WebSocket webSocket;

			private WritableWebSocketConnection(WebSocket webSocket) {
				this.webSocket = webSocket;
			}

			@Override
			public void awaitWritable(Duration timeout) throws TimeoutException, InterruptedException {
				if (timeout.isNegative() || timeout.isZero()) {
					throw new IllegalArgumentException("WebSocket writable timeout must be positive");
				}
				long deadline = System.nanoTime() + timeout.toNanos();
				while (true) {
					if (Session.this.ended.get() || Session.this.closeDeadline.get() != null) {
						throw new WebSocketWriteNotAttempted.Closed("WebSocket is closed or closing");
					}
					if (this.webSocket.queueSize() == 0L) {
						return;
					}
					long remaining = deadline - System.nanoTime();
					if (remaining <= 0L) {
						throw new TimeoutException("WebSocket send buffer is full");
					}
					TimeUnit.NANOSECONDS.sleep(Math.min(remaining, WRITABLE_POLL_NANOS));
				}
			}

			@Override
			public synchronized void send(String text) {
				if (Session.this.ended.get()) {
					throw new WebSocketWriteNotAttempted.Closed("WebSocket is closed");
				}
				if (text.isEmpty()) {
					throw new WebSocketWriteNotAttempted.Message("WebSocket command must not be empty");
				}
				long size = Utf8.size(text);
				if (size > Session.this.maxMessageBytes) {
					throw new WebSocketWriteNotAttempted.Message("WebSocket command exceeds maxMessageBytes");
				}
				if (size > MAX_SEND_BYTES) {
					throw new WebSocketWriteNotAttempted.Message(
							"WebSocket command exceeds OkHttp's 16 MiB send limit");
				}
				if (this.webSocket.queueSize() != 0L) {
					throw new WebSocketWriteNotAttempted.Busy("WebSocket send buffer is full; command was not queued");
				}
				if (!this.webSocket.send(text)) {
					throw new WebSocketWriteNotAttempted.Closed("WebSocket is closed; command was not queued");
				}
			}

			@Override
			public void close() {
				// Abort independently of a running listener. The owned executor
				// serializes notification after that listener.
				if (Session.this.ended.compareAndSet(false, true)) {
					stop(1000);
				}
			}

		}

	}

}
