/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.annotation.provider.sampling;

import java.util.List;
import java.util.function.Function;

import io.modelcontextprotocol.spec.McpSchema;
import io.modelcontextprotocol.spec.McpSchema.CreateMessageRequest;
import io.modelcontextprotocol.spec.McpSchema.CreateMessageResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import org.springframework.ai.mcp.annotation.McpSampling;
import org.springframework.ai.mcp.annotation.method.sampling.AsyncSamplingSpecification;
import org.springframework.ai.mcp.annotation.method.sampling.SamplingTestHelper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests for {@link AsyncMcpSamplingProvider}.
 *
 * @author Christian Tzolov
 */
public class AsyncMcpSamplingProviderTests {

	@Test
	void testGetSamplingHandler() {
		// Create a class with only one valid sampling method
		class SingleValidMethod {

			@McpSampling(clients = "test-client")
			public Mono<CreateMessageResult> handleAsyncSamplingRequest(CreateMessageRequest request) {
				return Mono.just(CreateMessageResult.builder(McpSchema.Role.ASSISTANT,
						TextContent.builder("This is an async response to the sampling request").build(), "test-model")
					.build());
			}

		}

		SingleValidMethod example = new SingleValidMethod();
		AsyncMcpSamplingProvider provider = new AsyncMcpSamplingProvider(List.of(example));

		List<AsyncSamplingSpecification> samplingSpecs = provider.getSamplingSpecifictions();

		Function<CreateMessageRequest, Mono<CreateMessageResult>> handler = samplingSpecs.get(0).samplingHandler();

		assertThat(handler).isNotNull();

		CreateMessageRequest request = SamplingTestHelper.createSampleRequest();
		Mono<CreateMessageResult> resultMono = handler.apply(request);

		StepVerifier.create(resultMono).assertNext(result -> {
			assertThat(result).isNotNull();
			assertThat(result.content()).isInstanceOf(TextContent.class);
			assertThat(((TextContent) result.content()).text())
				.isEqualTo("This is an async response to the sampling request");
		}).verifyComplete();
	}

	@Test
	void testNullSamplingObjects() {
		assertThatThrownBy(() -> new AsyncMcpSamplingProvider(null)).isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("samplingObjects cannot be null");
	}

	@Test
	void testDirectResultMethod() {
		// Create a class with only the direct result method
		class DirectResultOnly {

			@McpSampling(clients = "test-client")
			public Mono<CreateMessageResult> handleDirectSamplingRequest(CreateMessageRequest request) {
				return Mono.just(CreateMessageResult.builder(McpSchema.Role.ASSISTANT,
						TextContent.builder("This is a direct response to the sampling request").build(), "test-model")
					.build());
			}

		}

		DirectResultOnly example = new DirectResultOnly();
		AsyncMcpSamplingProvider provider = new AsyncMcpSamplingProvider(List.of(example));

		List<AsyncSamplingSpecification> samplingSpecs = provider.getSamplingSpecifictions();

		Function<CreateMessageRequest, Mono<CreateMessageResult>> handler = samplingSpecs.get(0).samplingHandler();

		assertThat(handler).isNotNull();

		CreateMessageRequest request = SamplingTestHelper.createSampleRequest();
		Mono<CreateMessageResult> resultMono = handler.apply(request);

		StepVerifier.create(resultMono).assertNext(result -> {
			assertThat(result).isNotNull();
			assertThat(result.content()).isInstanceOf(TextContent.class);
			assertThat(((TextContent) result.content()).text())
				.isEqualTo("This is a direct response to the sampling request");
		}).verifyComplete();
	}

}
