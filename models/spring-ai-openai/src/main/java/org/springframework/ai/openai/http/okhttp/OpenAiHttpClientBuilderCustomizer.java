/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.openai.http.okhttp;

/**
 * Callback for customizing the {@link SpringAiOpenAiHttpClient.Builder} used by every
 * OpenAI {@code *Model} before the underlying {@code OkHttpClient} is built. Implement
 * this interface to register OkHttp interceptors (for example, a Spring Security OAuth2
 * client-credentials interceptor), swap the dispatcher {@code ExecutorService}, or tweak
 * any other OkHttp setting exposed by the builder.
 *
 * @author Thomas Vitale
 * @since 2.0.0
 */
@FunctionalInterface
public interface OpenAiHttpClientBuilderCustomizer {

	/**
	 * Customize the {@link SpringAiOpenAiHttpClient.Builder} prior to building the
	 * underlying OkHttp client.
	 * @param builder the builder to customize
	 */
	void customize(SpringAiOpenAiHttpClient.Builder builder);

}
