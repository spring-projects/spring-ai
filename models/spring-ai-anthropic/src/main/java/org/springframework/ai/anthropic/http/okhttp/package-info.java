/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

/**
 * Spring AI's customized OkHttp-backed implementation of the Anthropic Java SDK's
 * {@link com.anthropic.core.http.HttpClient} contract. Exists to wire Micrometer
 * HTTP-layer observability (span + metric + {@code traceparent} propagation) onto the
 * underlying OkHttp client, which the SDK's stock {@code AnthropicOkHttpClient.Builder}
 * does not expose a seam for. See the SDK's
 * <a href="https://platform.claude.com/docs/en/api/sdks/java#custom-http-client">Custom
 * HTTP client</a> guide for the integration pattern.
 *
 * @since 2.0.0
 * @see org.springframework.ai.anthropic.http.okhttp.SpringAiAnthropicHttpClient
 */
@NullMarked
package org.springframework.ai.anthropic.http.okhttp;

import org.jspecify.annotations.NullMarked;
