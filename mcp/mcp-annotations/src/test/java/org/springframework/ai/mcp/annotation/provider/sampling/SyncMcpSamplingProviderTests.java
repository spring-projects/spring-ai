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

import org.springframework.ai.mcp.annotation.McpSampling;
import org.springframework.ai.mcp.annotation.method.sampling.SamplingTestHelper;
import org.springframework.ai.mcp.annotation.method.sampling.SyncSamplingSpecification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests for {@link SyncMcpSamplingProvider}.
 *
 * @author Christian Tzolov
 */
public class SyncMcpSamplingProviderTests {

	@Test
	void testGetSamplingHandler() {
		// Create a class with only one valid sampling method
		class SingleValidMethod {

			@McpSampling(clients = "test-client")
			public CreateMessageResult handleSamplingRequest(CreateMessageRequest request) {
				return CreateMessageResult
					.builder(McpSchema.Role.ASSISTANT,
							TextContent.builder("This is a response to the sampling request").build(), "test-model")
					.build();
			}

		}

		SingleValidMethod example = new SingleValidMethod();
		SyncMcpSamplingProvider provider = new SyncMcpSamplingProvider(List.of(example));

		List<SyncSamplingSpecification> samplingSpecs = provider.getSamplingSpecifications();

		Function<CreateMessageRequest, CreateMessageResult> handler = samplingSpecs.get(0).samplingHandler();

		assertThat(handler).isNotNull();

		CreateMessageRequest request = SamplingTestHelper.createSampleRequest();
		CreateMessageResult result = handler.apply(request);

		assertThat(result).isNotNull();
		assertThat(result.content()).isInstanceOf(TextContent.class);
		assertThat(((TextContent) result.content()).text()).isEqualTo("This is a response to the sampling request");
	}

	@Test
	void testNullSamplingObjects() {
		assertThatThrownBy(() -> new SyncMcpSamplingProvider(null)).isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("samplingObjects cannot be null");
	}

}
