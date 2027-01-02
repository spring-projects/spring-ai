/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.rag.preretrieval.query.transformation;

import java.util.List;

import org.junit.jupiter.api.Test;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.messages.part.ReasoningPart;
import org.springframework.ai.minimization.DataMinimizationPolicy;
import org.springframework.ai.minimization.RegexSensitiveDataDetector;
import org.springframework.ai.minimization.ReplacementStyle;
import org.springframework.ai.minimization.SensitiveDataPresentException;
import org.springframework.ai.rag.Query;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests for {@link SanitizingQueryTransformer}.
 *
 * @author Lordwill Kandiro
 */
class SanitizingQueryTransformerTests {

	@Test
	void rewritesQueryTextAndHistory() {
		SanitizingQueryTransformer transformer = new SanitizingQueryTransformer(maskingPolicy());
		Query query = Query.builder()
			.text("email ada@example.com")
			.history(new UserMessage("earlier bob@example.com"))
			.build();

		Query sanitized = transformer.transform(query);

		assertThat(sanitized.text()).isEqualTo("email [REDACTED:email]");
		assertThat(sanitized.history().get(0).getText()).isEqualTo("earlier [REDACTED:email]");
	}

	@Test
	void keepsANonBlankQueryWhenRemoveDeletesACardNumber() {
		DataMinimizationPolicy policy = DataMinimizationPolicy.builder()
			.detector(RegexSensitiveDataDetector.defaults())
			.replacement(ReplacementStyle.REMOVE)
			.build();
		SanitizingQueryTransformer transformer = new SanitizingQueryTransformer(policy);

		Query sanitized = transformer.transform(new Query("4111111111111111"));

		assertThat(sanitized.text()).isEqualTo("[REDACTED]");
	}

	@Test
	void keepsANonBlankQueryWhenRemoveDeletesEverything() {
		DataMinimizationPolicy policy = DataMinimizationPolicy.builder()
			.detector(RegexSensitiveDataDetector.defaults())
			.replacement(ReplacementStyle.REMOVE)
			.build();
		SanitizingQueryTransformer transformer = new SanitizingQueryTransformer(policy);

		Query sanitized = transformer.transform(new Query("ada@example.com"));

		assertThat(sanitized.text()).isEqualTo("[REDACTED]");
	}

	@Test
	void sanitizesEscapedSecretInQueryText() {
		SanitizingQueryTransformer transformer = new SanitizingQueryTransformer(maskingPolicy());

		Query sanitized = transformer.transform(new Query("{\"q\":\"ada\\u0040example.com\"}"));

		assertThat(sanitized.text()).doesNotContain("example.com");
	}

	@Test
	void failClosedThrows() {
		DataMinimizationPolicy policy = DataMinimizationPolicy.builder()
			.detector(RegexSensitiveDataDetector.defaults())
			.failClosed(true)
			.build();
		SanitizingQueryTransformer transformer = new SanitizingQueryTransformer(policy);

		assertThatThrownBy(() -> transformer.transform(new Query("ada@example.com")))
			.isInstanceOf(SensitiveDataPresentException.class);
	}

	@Test
	void sanitizesToolResponseHistory() {
		SanitizingQueryTransformer transformer = new SanitizingQueryTransformer(maskingPolicy());
		ToolResponseMessage toolResponse = ToolResponseMessage.builder()
			.responses(List.of(new ToolResponseMessage.ToolResponse("1", "lookup", "contact ada@example.com")))
			.build();
		Query query = Query.builder().text("continue").history(toolResponse).build();

		Query sanitized = transformer.transform(query);

		ToolResponseMessage rewritten = (ToolResponseMessage) sanitized.history().get(0);
		assertThat(rewritten.getResponses().get(0).responseData()).isEqualTo("contact [REDACTED:email]");
	}

	@Test
	void sanitizesAssistantToolCallArgumentsInHistory() {
		SanitizingQueryTransformer transformer = new SanitizingQueryTransformer(maskingPolicy());
		AssistantMessage assistant = AssistantMessage.builder()
			.toolCalls(List.of(new AssistantMessage.ToolCall("1", "function", "lookup", "{\"q\":\"ada@example.com\"}")))
			.build();
		Query query = Query.builder().text("continue").history(assistant).build();

		Query sanitized = transformer.transform(query);

		AssistantMessage rewritten = (AssistantMessage) sanitized.history().get(0);
		assertThat(rewritten.getToolCalls().get(0).arguments()).isEqualTo("{\"q\":\"[REDACTED:email]\"}");
	}

	@Test
	void sanitizesAssistantReasoningInHistory() {
		SanitizingQueryTransformer transformer = new SanitizingQueryTransformer(maskingPolicy());
		AssistantMessage assistant = AssistantMessage.builder()
			.reasoning(ReasoningPart.of("contact ada@example.com"))
			.content("done")
			.build();
		Query query = Query.builder().text("continue").history(assistant).build();

		Query sanitized = transformer.transform(query);

		AssistantMessage rewritten = (AssistantMessage) sanitized.history().get(0);
		assertThat(rewritten.getReasoning().get(0).text()).isEqualTo("contact [REDACTED:email]");
	}

	private static DataMinimizationPolicy maskingPolicy() {
		return DataMinimizationPolicy.builder()
			.detector(RegexSensitiveDataDetector.defaults())
			.replacement(ReplacementStyle.MASK)
			.build();
	}

}
