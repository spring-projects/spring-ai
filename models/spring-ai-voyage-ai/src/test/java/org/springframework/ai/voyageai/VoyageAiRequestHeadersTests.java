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

package org.springframework.ai.voyageai;

import java.util.List;

import org.junit.jupiter.api.Test;

import org.springframework.ai.voyageai.api.VoyageAiApi;
import org.springframework.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * Tests the headers that Voyage AI asks wrappers of its API to send, on the wire.
 */
class VoyageAiRequestHeadersTests {

	private final MockVoyageAi voyage = new MockVoyageAi();

	private static org.springframework.test.web.client.ResponseCreator json(String body) {
		return withSuccess(body, MediaType.APPLICATION_JSON);
	}

	@Test
	void everyEndpointSendsTheModelOfTheBodyAndTheWrapper() {
		var embeddingsExpectation = this.voyage.expectPost("/v1/embeddings");
		embeddingsExpectation.andExpect(header("X-Voyage-Model", "voyage-4-lite"))
			.andExpect(jsonPath("$.model").value("voyage-4-lite"))
			.andRespond(MockVoyageAi.embeddings(1, 0, MockVoyageAi.USAGE));
		this.voyage.expectPost("/v1/contextualizedembeddings")
			.andExpect(header("X-Voyage-Model", "voyage-context-3"))
			.andExpect(jsonPath("$.model").value("voyage-context-3"))
			.andRespond(json("{\"data\":[{\"index\":0,\"data\":[{\"embedding\":[1.0],\"index\":0}]}],"
					+ "\"model\":\"voyage-context-3\",\"usage\":{\"total_tokens\":1}}"));
		this.voyage.expectPost("/v1/multimodalembeddings")
			.andExpect(header("X-Voyage-Model", "voyage-multimodal-3.5"))
			.andExpect(jsonPath("$.model").value("voyage-multimodal-3.5"))
			.andRespond(MockVoyageAi.embeddings(1, 0, MockVoyageAi.USAGE));
		this.voyage.expectPost("/v1/rerank")
			.andExpect(header("X-Voyage-Model", "rerank-3-lite"))
			.andExpect(jsonPath("$.model").value("rerank-3-lite"))
			.andRespond(json("{\"data\":[{\"index\":0,\"relevance_score\":0.5}],\"model\":\"rerank-3-lite\","
					+ "\"usage\":{\"total_tokens\":1}}"));

		this.voyage.api.embeddings(new VoyageAiApi.EmbeddingRequest(List.of("a"), "voyage-4-lite", null, null, null));
		this.voyage.api.contextualizedEmbeddings(new VoyageAiApi.ContextualizedEmbeddingRequest(List.of(List.of("a")),
				"voyage-context-3", VoyageAiApi.InputType.QUERY, null, null, null));
		this.voyage.api.multimodalEmbeddings(new VoyageAiApi.MultimodalEmbeddingRequest(
				List.of(new VoyageAiApi.MultimodalInput(List.of(VoyageAiApi.ContentPart.text("a")))),
				"voyage-multimodal-3.5", null, null, null));
		this.voyage.api.rerank(new VoyageAiApi.RerankRequest("q", List.of("a"), "rerank-3-lite", null, null, null));
		this.voyage.server.verify();
	}

	@Test
	void theWrapperNamesSpringAiAndTheUserAgentIsNotAVoyageSdkOne() {
		this.voyage.expectPost("/v1/embeddings").andExpect(request -> {
			String wrapper = request.getHeaders().getFirst("X-Voyage-Wrapper");
			assertThat(wrapper).matches("spring-ai/[^|/\\s]+");
			assertThat(request.getHeaders().getFirst("User-Agent")).isEqualTo("spring-ai-voyage-ai")
				.doesNotStartWith("voyageai");
		}).andRespond(MockVoyageAi.embeddings(1, 0, MockVoyageAi.USAGE));
		this.voyage.api.embeddings(new VoyageAiApi.EmbeddingRequest(List.of("a"), "voyage-4", null, null, null));
		this.voyage.server.verify();
	}

}
