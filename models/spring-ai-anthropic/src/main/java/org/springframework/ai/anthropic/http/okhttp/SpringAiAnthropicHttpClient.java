/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.anthropic.http.okhttp;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Proxy;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.X509TrustManager;

import com.anthropic.backends.Backend;
import com.anthropic.core.RequestOptions;
import com.anthropic.core.Timeout;
import com.anthropic.core.http.Headers;
import com.anthropic.core.http.HttpClient;
import com.anthropic.core.http.HttpMethod;
import com.anthropic.core.http.HttpRequest;
import com.anthropic.core.http.HttpRequestBody;
import com.anthropic.core.http.HttpResponse;
import com.anthropic.core.http.ProxyAuthenticator;
import com.anthropic.errors.AnthropicIoException;
import io.micrometer.context.ContextExecutorService;
import io.micrometer.context.ContextSnapshotFactory;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tag;
import io.micrometer.core.instrument.binder.okhttp3.OkHttpConnectionPoolMetrics;
import io.micrometer.core.instrument.binder.okhttp3.OkHttpObservationInterceptor;
import io.micrometer.observation.ObservationRegistry;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.ConnectionPool;
import okhttp3.Dispatcher;
import okhttp3.HttpUrl;
import okhttp3.Interceptor;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okio.BufferedSink;
import okio.Okio;
import org.jspecify.annotations.Nullable;

/**
 * OkHttp-backed {@link HttpClient} for the Anthropic Java SDK, with Micrometer's
 * {@link OkHttpObservationInterceptor} attached so each HTTP attempt produces an
 * observation (span + metric + traceparent propagation). When a {@link MeterRegistry} is
 * supplied, {@link OkHttpConnectionPoolMetrics} is also bound. We own this code because
 * the SDK's stock {@code AnthropicOkHttpClient.Builder} doesn't expose an interceptor
 * seam — see the SDK's
 * <a href="https://platform.claude.com/docs/en/api/sdks/java#custom-http-client">Custom
 * HTTP client</a> guide for the integration pattern and
 * <a href="https://github.com/anthropics/anthropic-sdk-java/pull/315">anthropic-sdk-java
 * #315</a> for the upstream fix being tracked.
 *
 * <p>
 * <b>Attribution:</b> the body of this class is a Java port of {@code OkHttpClient} from
 * {@code anthropic-java-client-okhttp} (Apache License 2.0, authored by Anthropic). Only
 * the Micrometer wiring in {@link Builder#build()} is original to Spring AI.
 *
 * @author Soby Chacko
 * @since 2.0.0
 */
public final class SpringAiAnthropicHttpClient implements HttpClient {

	private final OkHttpClient okHttpClient;

	private final Backend backend;

	private final boolean ownsDispatcherExecutor;

	private SpringAiAnthropicHttpClient(OkHttpClient okHttpClient, Backend backend, boolean ownsDispatcherExecutor) {
		this.okHttpClient = okHttpClient;
		this.backend = backend;
		this.ownsDispatcherExecutor = ownsDispatcherExecutor;
	}

	public static Builder builder() {
		return new Builder();
	}

	/** Test-only accessor */
	OkHttpClient getOkHttpClient() {
		return this.okHttpClient;
	}

	@Override
	public HttpResponse execute(HttpRequest request, RequestOptions requestOptions) {
		HttpRequest preparedRequest = prepareRequest(request);
		Call call = newCall(preparedRequest, requestOptions);
		try {
			return this.backend.prepareResponse(toHttpResponse(call.execute(), call));
		}
		catch (IOException e) {
			throw new AnthropicIoException("Request failed", e);
		}
		finally {
			preparedRequest.body().ifPresent(HttpRequestBody::close);
		}
	}

	@Override
	public CompletableFuture<HttpResponse> executeAsync(HttpRequest request, RequestOptions requestOptions) {
		HttpRequest preparedRequest = prepareRequest(request);
		CompletableFuture<HttpResponse> future = new CompletableFuture<>();

		Call call = newCall(preparedRequest, requestOptions);
		call.enqueue(new Callback() {
			@Override
			public void onResponse(Call call, Response response) {
				future
					.complete(SpringAiAnthropicHttpClient.this.backend.prepareResponse(toHttpResponse(response, call)));
			}

			@Override
			public void onFailure(Call call, IOException e) {
				future.completeExceptionally(new AnthropicIoException("Request failed", e));
			}
		});

		future.whenComplete((unused, error) -> {
			if (error instanceof CancellationException) {
				call.cancel();
			}
			preparedRequest.body().ifPresent(HttpRequestBody::close);
		});

		return future;
	}

	@Override
	public void close() {
		this.backend.close();
		if (this.ownsDispatcherExecutor) {
			this.okHttpClient.dispatcher().executorService().shutdown();
		}
		this.okHttpClient.connectionPool().evictAll();
		if (this.okHttpClient.cache() != null) {
			try {
				this.okHttpClient.cache().close();
			}
			catch (IOException ignored) {
				// Matches SDK behavior: cache close errors during shutdown are swallowed.
			}
		}
	}

	private HttpRequest prepareRequest(HttpRequest request) {
		HttpRequest prepared = this.backend.prepareRequest(request);
		HttpRequest resolved = resolveUrl(prepared);
		return this.backend.authorizeRequest(resolved);
	}

	// OkHttp can replay a 503 with Retry-After: 0 before the SDK sees the response.
	// Keep the delay on the network response's request while OkHttp decides on a
	// follow-up. This leaves connection recovery and redirects unchanged.
	private static Response deferRetryAfter(Interceptor.Chain chain) throws IOException {
		Response response = chain.proceed(chain.request());
		if (response.code() != 503 || response.header("Retry-After") == null) {
			return response;
		}
		Request tagged = response.request()
			.newBuilder()
			.tag(RetryAfter.class, new RetryAfter(response.request(), response.headers()))
			.build();
		return response.newBuilder().request(tagged).removeHeader("Retry-After").build();
	}

	private static Response restoreRetryAfter(Interceptor.Chain chain) throws IOException {
		Response response = chain.proceed(chain.request());
		Response network = response.networkResponse();
		if (response.code() != 503 || network == null) {
			return response;
		}
		RetryAfter original = network.request().tag(RetryAfter.class);
		if (original == null) {
			return response;
		}
		Response restored = network.newBuilder().request(original.request()).headers(original.headers()).build();
		// Preserve transparent gzip decoding by adding back only the missing fields.
		Response.Builder result = response.newBuilder().networkResponse(restored);
		for (String value : original.headers().values("Retry-After")) {
			result.addHeader("Retry-After", value);
		}
		return result.build();
	}

	private Call newCall(HttpRequest request, RequestOptions requestOptions) {
		OkHttpClient.Builder clientBuilder = this.okHttpClient.newBuilder();

		requestOptions.timeout()
			.ifPresent(perCallTimeout -> clientBuilder.connectTimeout(perCallTimeout.connect())
				.readTimeout(perCallTimeout.read())
				.writeTimeout(perCallTimeout.write())
				.callTimeout(perCallTimeout.request()));

		// Set by the SDK for requests that must not follow redirects, such as the
		// workload identity token exchange.
		requestOptions.followRedirects().ifPresent(clientBuilder::followRedirects);

		OkHttpClient client = clientBuilder.build();
		return client.newCall(toRequestWithStainlessHeaders(request, client));
	}

	// URL is expected to be fully resolved by `prepareRequest()`; read directly from
	// baseUrl.
	private static Request toRequestWithStainlessHeaders(HttpRequest request, OkHttpClient client) {
		RequestBody body = toOkHttpRequestBody(request.body().orElse(null));
		if (body == null && requiresBody(request.method())) {
			body = RequestBody.create("", null);
		}

		String baseUrl = request.baseUrl();
		Request.Builder builder = new Request.Builder().url(baseUrl).method(request.method().name(), body);

		Headers headers = request.headers();
		for (String name : headers.names()) {
			for (String value : headers.values(name)) {
				builder.addHeader(name, value);
			}
		}

		if (!headers.names().contains("X-Stainless-Read-Timeout") && client.readTimeoutMillis() != 0) {
			builder.addHeader("X-Stainless-Read-Timeout",
					Long.toString(Duration.ofMillis(client.readTimeoutMillis()).getSeconds()));
		}
		if (!headers.names().contains("X-Stainless-Timeout") && client.callTimeoutMillis() != 0) {
			builder.addHeader("X-Stainless-Timeout",
					Long.toString(Duration.ofMillis(client.callTimeoutMillis()).getSeconds()));
		}

		return builder.build();
	}

	// URL is computed from scratch; client may be null (proxy-authenticator path).
	private static Request toRequestComputeUrl(HttpRequest request, @Nullable OkHttpClient client) {
		RequestBody body = toOkHttpRequestBody(request.body().orElse(null));
		if (body == null && requiresBody(request.method())) {
			body = RequestBody.create("", null);
		}

		Request.Builder builder = new Request.Builder().url(toUrl(request)).method(request.method().name(), body);

		Headers headers = request.headers();
		for (String name : headers.names()) {
			for (String value : headers.values(name)) {
				builder.addHeader(name, value);
			}
		}

		if (client != null) {
			if (!headers.names().contains("X-Stainless-Read-Timeout") && client.readTimeoutMillis() != 0) {
				builder.addHeader("X-Stainless-Read-Timeout",
						Long.toString(Duration.ofMillis(client.readTimeoutMillis()).getSeconds()));
			}
			if (!headers.names().contains("X-Stainless-Timeout") && client.callTimeoutMillis() != 0) {
				builder.addHeader("X-Stainless-Timeout",
						Long.toString(Duration.ofMillis(client.callTimeoutMillis()).getSeconds()));
			}
		}

		return builder.build();
	}

	private HttpRequest resolveUrl(HttpRequest request) {
		return request.toBuilder().baseUrl(toUrl(request)).build();
	}

	private static String toUrl(HttpRequest request) {
		HttpUrl.Builder builder = HttpUrl.get(request.baseUrl()).newBuilder();
		for (String segment : request.pathSegments()) {
			builder.addPathSegment(segment);
		}
		for (String key : request.queryParams().keys()) {
			for (String value : request.queryParams().values(key)) {
				builder.addQueryParameter(key, value);
			}
		}
		return builder.toString();
	}

	private static boolean requiresBody(HttpMethod method) {
		return method == HttpMethod.POST || method == HttpMethod.PUT || method == HttpMethod.PATCH;
	}

	private static @Nullable RequestBody toOkHttpRequestBody(@Nullable HttpRequestBody source) {
		if (source == null) {
			return null;
		}
		final String mediaTypeString = source.contentType();
		final MediaType mediaType = mediaTypeString != null ? MediaType.parse(mediaTypeString) : null;
		final long length = source.contentLength();

		return new RequestBody() {
			@Override
			public @Nullable MediaType contentType() {
				return mediaType;
			}

			@Override
			public long contentLength() {
				return length;
			}

			@Override
			public boolean isOneShot() {
				return !source.repeatable();
			}

			@Override
			public void writeTo(BufferedSink sink) throws IOException {
				source.writeTo(sink.outputStream());
			}
		};
	}

	/**
	 * Converts an OkHttp response to the SDK's {@link HttpResponse}.
	 * @param response the OkHttp response
	 * @param call the call to cancel on a close that races a read, or {@code null} if it
	 * can't be cancelled
	 * @return the SDK response
	 */
	private static HttpResponse toHttpResponse(Response response, @Nullable Call call) {
		final Headers headers = toAnthropicHeaders(response.headers());
		final ResponseBody responseBody = response.body();
		final @Nullable ResponseBodyInputStream body = responseBody != null
				? new ResponseBodyInputStream(responseBody, call) : null;
		return new HttpResponse() {
			@Override
			public int statusCode() {
				return response.code();
			}

			@Override
			public Headers headers() {
				return headers;
			}

			@Override
			public InputStream body() {
				return Objects.requireNonNull(body, "Response has no body");
			}

			@Override
			public void close() {
				if (body != null) {
					body.close();
				}
			}
		};
	}

	private static HttpRequest toHttpRequest(Request request) {
		HttpRequest.Builder builder = HttpRequest.builder()
			.method(HttpMethod.valueOf(request.method()))
			.baseUrl(toBaseUrl(request.url()));
		for (String segment : request.url().pathSegments()) {
			builder.addPathSegment(segment);
		}
		for (String name : request.url().queryParameterNames()) {
			for (String value : request.url().queryParameterValues(name)) {
				if (value != null) {
					builder.putQueryParam(name, value);
				}
			}
		}
		okhttp3.Headers reqHeaders = request.headers();
		for (int i = 0, n = reqHeaders.size(); i < n; i++) {
			builder.putHeader(reqHeaders.name(i), reqHeaders.value(i));
		}
		RequestBody body = request.body();
		if (body != null) {
			builder.body(toHttpRequestBody(body));
		}
		return builder.build();
	}

	private static String toBaseUrl(HttpUrl url) {
		StringBuilder sb = new StringBuilder();
		sb.append(url.scheme()).append("://").append(url.host());
		if (url.port() != HttpUrl.defaultPort(url.scheme())) {
			sb.append(':').append(url.port());
		}
		return sb.toString();
	}

	private static HttpRequestBody toHttpRequestBody(RequestBody source) {
		final MediaType mediaType = source.contentType();
		final String mediaTypeString = mediaType != null ? mediaType.toString() : null;
		final long length;
		try {
			length = source.contentLength();
		}
		catch (IOException e) {
			throw new AnthropicIoException("Could not read content length", e);
		}
		final boolean isOneShot = source.isOneShot();

		return new HttpRequestBody() {
			@Override
			public @Nullable String contentType() {
				return mediaTypeString;
			}

			@Override
			public long contentLength() {
				return length;
			}

			@Override
			public boolean repeatable() {
				return !isOneShot;
			}

			@Override
			public void writeTo(OutputStream outputStream) {
				BufferedSink sink = Okio.buffer(Okio.sink(outputStream));
				try {
					source.writeTo(sink);
					sink.flush();
				}
				catch (IOException e) {
					throw new AnthropicIoException("Failed to write request body", e);
				}
			}

			@Override
			public void close() {
			}
		};
	}

	private static Headers toAnthropicHeaders(okhttp3.Headers okHttpHeaders) {
		Headers.Builder builder = Headers.builder();
		for (int i = 0, n = okHttpHeaders.size(); i < n; i++) {
			builder.put(okHttpHeaders.name(i), okHttpHeaders.value(i));
		}
		return builder.build();
	}

	/**
	 * A response body that one thread can close while another thread reads it, as happens
	 * when a stream is cancelled.
	 *
	 * <p>
	 * OkHttp's own close drains the rest of the body so the connection can be reused. On
	 * HTTP/1.1 that reads the socket source, and okio doesn't allow two threads to read
	 * one source at once, so a close that races a read would throw and leave the read
	 * blocked. Such a close cancels the call instead, which fails the read, and the
	 * reading thread closes the body once its read unwinds. A close with no read in
	 * flight closes the body directly, which keeps the connection reusable.
	 *
	 * <p>
	 * A Java port of {@code ResponseBodyInputStream} from the SDK's {@code OkHttpClient}.
	 */
	private static final class ResponseBodyInputStream extends InputStream {

		private final ResponseBody body;

		private final @Nullable Call call;

		private final InputStream delegate;

		private final Object lock = new Object();

		// Guarded by lock. No read starts once closed is set, so exactly one of close()
		// and the last read in flight closes the body.
		private boolean closed;

		private int readsInFlight;

		ResponseBodyInputStream(ResponseBody body, @Nullable Call call) {
			this.body = body;
			this.call = call;
			this.delegate = body.byteStream();
		}

		@Override
		public int read() throws IOException {
			readStarts();
			try {
				return this.delegate.read();
			}
			finally {
				readEnds();
			}
		}

		@Override
		public int read(byte[] b, int off, int len) throws IOException {
			readStarts();
			try {
				return this.delegate.read(b, off, len);
			}
			finally {
				readEnds();
			}
		}

		@Override
		public int available() throws IOException {
			readStarts();
			try {
				return this.delegate.available();
			}
			finally {
				readEnds();
			}
		}

		@Override
		public void close() {
			boolean readInFlight;
			synchronized (this.lock) {
				if (this.closed) {
					return;
				}
				this.closed = true;
				readInFlight = this.readsInFlight > 0;
			}
			if (!readInFlight) {
				this.body.close();
			}
			else if (this.call != null) {
				this.call.cancel();
			}
		}

		private void readStarts() throws IOException {
			synchronized (this.lock) {
				if (this.closed) {
					throw new IOException("closed");
				}
				this.readsInFlight++;
			}
		}

		private void readEnds() {
			boolean closeBody;
			synchronized (this.lock) {
				closeBody = --this.readsInFlight == 0 && this.closed;
			}
			if (closeBody) {
				this.body.close();
			}
		}

	}

	/**
	 * Builder for {@link SpringAiAnthropicHttpClient}. Mirrors the upstream
	 * {@code com.anthropic.client.okhttp.OkHttpClient.Builder} surface, with two
	 * additional optional inputs: an {@link ObservationRegistry} (defaults to
	 * {@link ObservationRegistry#NOOP}) and a {@link MeterRegistry} (optional; when
	 * supplied, OkHttp connection-pool gauges are bound to it).
	 */
	public static final class Builder {

		private static final String OBSERVATION_NAME = "okhttp.requests";

		private Timeout timeout = Timeout.builder().build();

		private @Nullable Proxy proxy;

		private @Nullable Backend backend;

		private @Nullable ProxyAuthenticator proxyAuthenticator;

		private @Nullable Integer maxIdleConnections;

		private @Nullable Duration keepAliveDuration;

		private @Nullable ExecutorService dispatcherExecutorService;

		private @Nullable SSLSocketFactory sslSocketFactory;

		private @Nullable X509TrustManager trustManager;

		private @Nullable HostnameVerifier hostnameVerifier;

		private ObservationRegistry observationRegistry = ObservationRegistry.NOOP;

		private @Nullable MeterRegistry meterRegistry;

		private Iterable<Tag> meterTags = Collections.emptyList();

		private final List<Interceptor> interceptors = new ArrayList<>();

		private Builder() {
		}

		public Builder timeout(Timeout timeout) {
			this.timeout = timeout;
			return this;
		}

		public Builder timeout(Duration timeout) {
			return timeout(Timeout.builder().request(timeout).build());
		}

		public Builder proxy(@Nullable Proxy proxy) {
			this.proxy = proxy;
			return this;
		}

		public Builder backend(Backend backend) {
			this.backend = backend;
			return this;
		}

		public Builder proxyAuthenticator(@Nullable ProxyAuthenticator proxyAuthenticator) {
			this.proxyAuthenticator = proxyAuthenticator;
			return this;
		}

		public Builder maxIdleConnections(@Nullable Integer maxIdleConnections) {
			this.maxIdleConnections = maxIdleConnections;
			return this;
		}

		public Builder keepAliveDuration(@Nullable Duration keepAliveDuration) {
			this.keepAliveDuration = keepAliveDuration;
			return this;
		}

		/**
		 * Sets the executor used by the OkHttp dispatcher. When supplied, the caller owns
		 * the executor's lifecycle — {@link SpringAiAnthropicHttpClient#close()} will not
		 * shut it down. When null, an internal default is created and closed with the
		 * client.
		 */
		public Builder dispatcherExecutorService(@Nullable ExecutorService dispatcherExecutorService) {
			this.dispatcherExecutorService = dispatcherExecutorService;
			return this;
		}

		public Builder sslSocketFactory(@Nullable SSLSocketFactory sslSocketFactory) {
			this.sslSocketFactory = sslSocketFactory;
			return this;
		}

		public Builder trustManager(@Nullable X509TrustManager trustManager) {
			this.trustManager = trustManager;
			return this;
		}

		public Builder hostnameVerifier(@Nullable HostnameVerifier hostnameVerifier) {
			this.hostnameVerifier = hostnameVerifier;
			return this;
		}

		/**
		 * Registers the Micrometer observation registry used by the OkHttp interceptor.
		 * Defaults to {@link ObservationRegistry#NOOP}, which makes the interceptor a
		 * no-op — no metric/span overhead in environments that don't wire observability.
		 */
		public Builder observationRegistry(ObservationRegistry observationRegistry) {
			this.observationRegistry = Objects.requireNonNull(observationRegistry, "observationRegistry");
			return this;
		}

		/**
		 * Registers a meter registry to bind OkHttp connection-pool gauges (active/idle
		 * connections). Optional; when omitted, no pool gauges are registered.
		 */
		public Builder meterRegistry(@Nullable MeterRegistry meterRegistry) {
			this.meterRegistry = meterRegistry;
			return this;
		}

		/**
		 * Tags applied to the connection-pool gauges registered with the
		 * {@link MeterRegistry}. Useful for distinguishing multiple clients writing pool
		 * metrics into the same registry (e.g. a sync and an async client sharing a
		 * registry). Has no effect when no meter registry is set.
		 */
		public Builder meterTags(Iterable<Tag> meterTags) {
			this.meterTags = Objects.requireNonNull(meterTags, "meterTags");
			return this;
		}

		/**
		 * Adds an OkHttp application interceptor. The observation interceptor is
		 * outermost (added first); user interceptors are nested inside it. Consequently,
		 * on the <em>request</em> path user interceptors execute after the observation
		 * interceptor, and on the <em>response</em> path they execute before it — the
		 * observation span is open for the full duration of the user interceptor's
		 * execution. Use this to attach cross-cutting concerns such as OAuth2
		 * bearer-token injection, custom logging, or tenant-propagation headers.
		 */
		public Builder interceptor(Interceptor interceptor) {
			this.interceptors.add(Objects.requireNonNull(interceptor, "interceptor"));
			return this;
		}

		public SpringAiAnthropicHttpClient build() {
			Backend resolvedBackend = Objects.requireNonNull(this.backend, "backend");

			OkHttpClient.Builder okBuilder = new OkHttpClient.Builder()
				// Recover from stale pooled connections (OkHttp's default); distinct from
				// the SDK's status-code/backoff retries, so no duplication. See gh-6318.
				.retryOnConnectionFailure(true)
				.pingInterval(Duration.ofMinutes(1))
				.connectTimeout(this.timeout.connect())
				.readTimeout(this.timeout.read())
				.writeTimeout(this.timeout.write())
				.callTimeout(this.timeout.request())
				.proxy(this.proxy);

			OkHttpObservationInterceptor observationInterceptor = OkHttpObservationInterceptor
				.builder(this.observationRegistry, OBSERVATION_NAME)
				.build();
			okBuilder.addInterceptor(observationInterceptor);

			for (Interceptor interceptor : this.interceptors) {
				okBuilder.addInterceptor(interceptor);
			}
			okBuilder.addInterceptor(SpringAiAnthropicHttpClient::restoreRetryAfter);
			okBuilder.addNetworkInterceptor(SpringAiAnthropicHttpClient::deferRetryAfter);

			if (this.proxyAuthenticator != null) {
				final ProxyAuthenticator pa = this.proxyAuthenticator;
				okBuilder.proxyAuthenticator((route, response) -> {
					Proxy routeProxy = route != null ? route.proxy() : Proxy.NO_PROXY;
					Optional<HttpRequest> authed = pa.authenticate(routeProxy, toHttpRequest(response.request()),
							toHttpResponse(response, null));
					return authed.map(req -> toRequestComputeUrl(req, null)).orElse(null);
				});
			}

			ExecutorService userDispatcherExecutor = this.dispatcherExecutorService;
			boolean ownsDispatcherExecutor = userDispatcherExecutor == null;
			ExecutorService dispatcherBase = (userDispatcherExecutor != null) ? userDispatcherExecutor
					: defaultDispatcherExecutor();
			ExecutorService dispatcherExecutor = ContextExecutorService.wrap(dispatcherBase,
					ContextSnapshotFactory.builder().build());
			okBuilder.dispatcher(new Dispatcher(dispatcherExecutor));

			if (this.maxIdleConnections != null && this.keepAliveDuration != null) {
				okBuilder.connectionPool(new ConnectionPool(this.maxIdleConnections, this.keepAliveDuration.toNanos(),
						TimeUnit.NANOSECONDS));
			}
			else if ((this.maxIdleConnections == null) != (this.keepAliveDuration == null)) {
				throw new IllegalStateException(
						"Both or none of `maxIdleConnections` and `keepAliveDuration` must be set, but only one was set");
			}

			if (this.sslSocketFactory != null && this.trustManager != null) {
				okBuilder.sslSocketFactory(this.sslSocketFactory, this.trustManager);
			}
			else if ((this.sslSocketFactory == null) != (this.trustManager == null)) {
				throw new IllegalStateException(
						"Both or none of `sslSocketFactory` and `trustManager` must be set, but only one was set");
			}

			if (this.hostnameVerifier != null) {
				okBuilder.hostnameVerifier(this.hostnameVerifier);
			}

			OkHttpClient okClient = okBuilder.build();
			// Same-host traffic: raise per-host limit to overall request limit. Matches
			// the SDK's tuning at the bottom of `OkHttpClient.Builder.build()`.
			okClient.dispatcher().setMaxRequestsPerHost(okClient.dispatcher().getMaxRequests());

			if (this.meterRegistry != null) {
				new OkHttpConnectionPoolMetrics(okClient.connectionPool(), this.meterTags).bindTo(this.meterRegistry);
			}

			return new SpringAiAnthropicHttpClient(okClient, resolvedBackend, ownsDispatcherExecutor);
		}

		// Replicates OkHttp's default dispatcher so wrapping for context propagation
		// preserves the standard "OkHttp Dispatcher-N" thread names.
		private static ExecutorService defaultDispatcherExecutor() {
			AtomicInteger counter = new AtomicInteger(1);
			ThreadFactory threadFactory = runnable -> {
				Thread thread = new Thread(runnable, "OkHttp Dispatcher-" + counter.getAndIncrement());
				thread.setDaemon(false);
				return thread;
			};
			return new ThreadPoolExecutor(0, Integer.MAX_VALUE, 60L, TimeUnit.SECONDS, new SynchronousQueue<>(),
					threadFactory);
		}

	}

	private record RetryAfter(Request request, okhttp3.Headers headers) {
	}

}
