/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.client.advisor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;

import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisor;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.GuardrailRefusal;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.minimization.DataMinimizationPolicy;
import org.springframework.core.Ordered;
import org.springframework.util.Assert;

/**
 * Advisor that redacts or blocks sensitive text in the assembled {@link Prompt} before
 * the model call. It inspects user, system, assistant, and tool-response text, as well as
 * assistant tool-call arguments, unsigned reasoning text, and the
 * {@code reasoningContent}, {@code thinking}, {@code thinking_content}, and
 * {@code openai.tool_calls.additional_properties} metadata keys. Tool-call arguments that
 * are JSON are rewritten key by key and value by value so the JSON stays valid. Signed
 * reasoning, signed text, signed tool calls, signed tool results, unknown parts, and part
 * payloads cannot be rewritten, so a match there blocks the call. Media content and
 * attributes are not inspected. The default order places this advisor close to the model,
 * after retrieval advisors whose default order is {@code 0}. Query transformers that call
 * a model run before this advisor, so a retrieval flow should also register
 * {@code SanitizingQueryTransformer}.
 *
 * @author Lordwill Kandiro
 * @since 2.1.2
 */
public final class DataMinimizationAdvisor implements CallAdvisor, StreamAdvisor {

	/**
	 * Context key holding the number of matches found in the request.
	 */
	public static final String CONTEXT_MATCH_COUNT = "dataMinimization.matchCount";

	/**
	 * Default advisor order: after retrieval and memory advisors, and before the model
	 * call.
	 */
	public static final int DEFAULT_ORDER = Ordered.LOWEST_PRECEDENCE - 1000;

	static final String DEFAULT_FAILURE_RESPONSE = "Request blocked: sensitive data detected by DataMinimizationPolicy (fail-closed).";

	private final MessageMinimizer minimizer;

	private final int order;

	private final String failureResponse;

	private DataMinimizationAdvisor(DataMinimizationPolicy policy, int order, String failureResponse) {
		this.minimizer = new MessageMinimizer(policy);
		this.order = order;
		this.failureResponse = failureResponse;
	}

	public static Builder builder(DataMinimizationPolicy policy) {
		return new Builder(policy);
	}

	@Override
	public String getName() {
		return getClass().getSimpleName();
	}

	@Override
	public int getOrder() {
		return this.order;
	}

	@Override
	public ChatClientResponse adviseCall(ChatClientRequest chatClientRequest, CallAdvisorChain callAdvisorChain) {
		SanitizedRequest sanitized = sanitizeRequest(chatClientRequest);
		if (sanitized.blocked()) {
			return failureResponse(chatClientRequest);
		}
		return callAdvisorChain.nextCall(sanitized.request());
	}

	@Override
	public Flux<ChatClientResponse> adviseStream(ChatClientRequest chatClientRequest,
			StreamAdvisorChain streamAdvisorChain) {
		SanitizedRequest sanitized = sanitizeRequest(chatClientRequest);
		if (sanitized.blocked()) {
			return Flux.just(failureResponse(chatClientRequest));
		}
		return streamAdvisorChain.nextStream(sanitized.request());
	}

	private SanitizedRequest sanitizeRequest(ChatClientRequest request) {
		Prompt prompt = request.prompt();
		List<Message> original = prompt.getInstructions();
		List<Message> sanitizedMessages = new ArrayList<>(original.size());
		int matchCount = 0;
		boolean blocked = false;

		for (Message message : original) {
			MessageMinimizer.Result result = this.minimizer.sanitize(message);
			matchCount += result.matchCount();
			if (result.blocked()) {
				blocked = true;
			}
			sanitizedMessages.add(result.message());
		}

		if (blocked) {
			return new SanitizedRequest(request, true);
		}

		Prompt sanitizedPrompt = prompt.mutate().messages(sanitizedMessages).build();
		Map<String, @Nullable Object> context = new HashMap<>(request.context());
		context.put(CONTEXT_MATCH_COUNT, matchCount);
		ChatClientRequest sanitizedRequest = request.mutate().prompt(sanitizedPrompt).context(context).build();
		return new SanitizedRequest(sanitizedRequest, false);
	}

	private ChatClientResponse failureResponse(ChatClientRequest chatClientRequest) {
		return ChatClientResponse.builder()
			.chatResponse(ChatResponse.builder()
				.generations(List.of(GuardrailRefusal.generation(this.failureResponse)))
				.build())
			.context(chatClientRequest.context())
			.build();
	}

	private record SanitizedRequest(ChatClientRequest request, boolean blocked) {
	}

	public static final class Builder {

		private final DataMinimizationPolicy policy;

		private int order = DEFAULT_ORDER;

		private String failureResponse = DEFAULT_FAILURE_RESPONSE;

		private Builder(DataMinimizationPolicy policy) {
			Assert.notNull(policy, "policy must not be null");
			this.policy = policy;
		}

		public Builder order(int order) {
			this.order = order;
			return this;
		}

		public Builder failureResponse(String failureResponse) {
			Assert.hasText(failureResponse, "failureResponse must not be blank");
			this.failureResponse = failureResponse;
			return this;
		}

		public DataMinimizationAdvisor build() {
			return new DataMinimizationAdvisor(this.policy, this.order, this.failureResponse);
		}

	}

}
