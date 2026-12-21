/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.anthropic.http.okhttp;

/**
 * Callback for customizing the {@link SpringAiAnthropicHttpClient.Builder} used by
 * {@link org.springframework.ai.anthropic.AnthropicChatModel} before the underlying
 * {@code OkHttpClient} is built. Implement this interface to register OkHttp interceptors
 * (for example, a Spring Security OAuth2 client-credentials interceptor), swap the
 * dispatcher {@code ExecutorService}, or tweak any other OkHttp setting exposed by the
 * builder.
 *
 * @author Ilayaperumal Gopinathan
 * @since 2.0.0
 */
@FunctionalInterface
public interface AnthropicHttpClientBuilderCustomizer {

	/**
	 * Customize the {@link SpringAiAnthropicHttpClient.Builder} prior to building the
	 * underlying OkHttp client.
	 * <p>
	 * This method is called <em>twice</em> per
	 * {@link org.springframework.ai.anthropic.AnthropicChatModel} instance — once for the
	 * synchronous client and once for the asynchronous client. Implementations must be
	 * idempotent; side effects that must fire exactly once (for example, registering an
	 * {@code EventListenerFactory} or binding external state) should guard against
	 * re-execution.
	 * @param builder the builder to customize
	 */
	void customize(SpringAiAnthropicHttpClient.Builder builder);

}
