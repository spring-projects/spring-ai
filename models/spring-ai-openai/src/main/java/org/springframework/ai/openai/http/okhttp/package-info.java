/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

/**
 * Spring AI's customized OkHttp-backed implementation of the OpenAI Java SDK's
 * {@link com.openai.core.http.HttpClient} and
 * {@link com.openai.core.http.WebSocketClient} contracts. Exists to wire Micrometer
 * HTTP-layer observability (span + metric + {@code traceparent} propagation) onto the
 * underlying OkHttp client, which the SDK's stock {@code OpenAiOkHttpClient.Builder} does
 * not expose a seam for. See the SDK's
 * <a href="https://github.com/openai/openai-java#custom-http-client">Custom HTTP
 * client</a> guide for the integration pattern.
 *
 * @since 2.0.0
 * @see org.springframework.ai.openai.http.okhttp.SpringAiOpenAiHttpClient
 */
@NullMarked
package org.springframework.ai.openai.http.okhttp;

import org.jspecify.annotations.NullMarked;
