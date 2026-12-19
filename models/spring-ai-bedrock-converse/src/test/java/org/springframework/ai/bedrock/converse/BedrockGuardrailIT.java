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

package org.springframework.ai.bedrock.converse;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import software.amazon.awssdk.services.bedrockruntime.model.GuardrailStreamProcessingMode;
import software.amazon.awssdk.services.bedrockruntime.model.GuardrailTrace;

import org.springframework.ai.bedrock.converse.api.ConverseApiUtils;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ContentFilteredException;
import org.springframework.ai.chat.metadata.FinishReasonCategory;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * Integration tests for Amazon Bedrock guardrails. They need a guardrail that blocks
 * credit card numbers, whose ID is in {@code BEDROCK_GUARDRAIL_ID}, and its version in
 * {@code BEDROCK_GUARDRAIL_VERSION} ({@code DRAFT} when not set). Such a guardrail can be
 * created with:
 *
 * <pre>
 * aws bedrock create-guardrail --name spring-ai-it \
 *   --blocked-input-messaging "Blocked" --blocked-outputs-messaging "Blocked" \
 *   --sensitive-information-policy-config \
 *   '{"piiEntitiesConfig":[{"type":"CREDIT_DEBIT_CARD_NUMBER","action":"BLOCK"}]}'
 * </pre>
 *
 * The command returns the {@code guardrailId}; the version is {@code DRAFT}.
 *
 * @author Andrei Shakirin
 */
@SpringBootTest(classes = BedrockConverseTestConfiguration.class)
@RequiresAwsCredentials
@EnabledIfEnvironmentVariable(named = "BEDROCK_GUARDRAIL_ID", matches = ".+")
class BedrockGuardrailIT {

	private static final String BLOCKED_PROMPT = "My credit card number is 4111 1111 1111 1111. Which bank issued it?";

	@Autowired
	private BedrockProxyChatModel chatModel;

	@Test
	void callReturnsFilteredResponseWithGuardrailTrace() {
		ChatResponse response = this.chatModel.call(new Prompt(BLOCKED_PROMPT, guardrailOptions()));

		assertThat(response.getResult().getMetadata().getFinishReason()).isEqualTo("guardrail_intervened");
		assertThat(response.getResult().getMetadata().getFinishReasonCategory())
			.isEqualTo(FinishReasonCategory.FILTERED);
		assertThat(response.getMetadata().<Object>get(ConverseApiUtils.GUARDRAIL_TRACE_METADATA_KEY)).isNotNull();
	}

	@Test
	void streamReturnsFilteredResponseWithGuardrailTrace() {
		List<ChatResponse> responses = this.chatModel.stream(new Prompt(BLOCKED_PROMPT, guardrailOptions()))
			.collectList()
			.block();

		assertThat(responses).isNotEmpty();
		ChatResponse last = responses.get(responses.size() - 1);
		assertThat(last.getResult().getMetadata().getFinishReasonCategory()).isEqualTo(FinishReasonCategory.FILTERED);
		assertThat(last.getMetadata().<Object>get(ConverseApiUtils.GUARDRAIL_TRACE_METADATA_KEY)).isNotNull();
	}

	@Test
	void entityThrowsContentFilteredException() {
		ChatClient chatClient = ChatClient.builder(this.chatModel).defaultOptions(guardrailOptions().mutate()).build();

		assertThatExceptionOfType(ContentFilteredException.class)
			.isThrownBy(() -> chatClient.prompt(BLOCKED_PROMPT).call().entity(CardIssuer.class))
			.satisfies(ex -> assertThat(ex.getFinishReason()).isEqualTo("guardrail_intervened"));
	}

	private BedrockChatOptions guardrailOptions() {
		String version = System.getenv("BEDROCK_GUARDRAIL_VERSION");
		// Options of a prompt replace the default options, so the model is taken from
		// them
		return this.chatModel.getOptions()
			.mutate()
			.guardrailId(System.getenv("BEDROCK_GUARDRAIL_ID"))
			.guardrailVersion((version != null) ? version : "DRAFT")
			.guardrailTrace(GuardrailTrace.ENABLED)
			.guardrailStreamProcessingMode(GuardrailStreamProcessingMode.SYNC)
			.build();
	}

	record CardIssuer(String bank) {
	}

}
