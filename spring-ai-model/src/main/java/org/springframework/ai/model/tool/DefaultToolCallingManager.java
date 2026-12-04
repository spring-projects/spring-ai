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

package org.springframework.ai.model.tool;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletionService;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import io.micrometer.observation.contextpropagation.ObservationThreadLocalAccessor;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.jspecify.annotations.Nullable;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.internal.ToolCallReactiveContextHolder;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.tool.execution.DefaultToolExecutionExceptionProcessor;
import org.springframework.ai.tool.execution.ToolExecutionException;
import org.springframework.ai.tool.execution.ToolExecutionExceptionProcessor;
import org.springframework.ai.tool.metadata.ToolMetadata;
import org.springframework.ai.tool.observation.DefaultToolCallingObservationConvention;
import org.springframework.ai.tool.observation.ToolCallingObservationContext;
import org.springframework.ai.tool.observation.ToolCallingObservationConvention;
import org.springframework.ai.tool.observation.ToolCallingObservationDocumentation;
import org.springframework.ai.tool.resolution.DelegatingToolCallbackResolver;
import org.springframework.ai.tool.resolution.ToolCallbackResolver;
import org.springframework.util.Assert;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

/**
 * Default implementation of {@link ToolCallingManager}.
 *
 * @author Thomas Vitale
 * @author chabinhwang
 * @author Christian Tzolov
 * @author Dimitar Proynov
 * @since 1.0.0
 */
public final class DefaultToolCallingManager implements ToolCallingManager {

	private static final Log logger = LogFactory.getLog(DefaultToolCallingManager.class);

	// @formatter:off

	private static final ObservationRegistry DEFAULT_OBSERVATION_REGISTRY
			= ObservationRegistry.NOOP;

	private static final ToolCallingObservationConvention DEFAULT_OBSERVATION_CONVENTION
			= new DefaultToolCallingObservationConvention();

	private static final ToolCallbackResolver DEFAULT_TOOL_CALLBACK_RESOLVER
			= new DelegatingToolCallbackResolver(List.of());

	private static final ToolExecutionExceptionProcessor DEFAULT_TOOL_EXECUTION_EXCEPTION_PROCESSOR
			= DefaultToolExecutionExceptionProcessor.builder().build();

	private static final boolean DEFAULT_RESOLUTION_FALLBACK_ENABLED = false;

	private static final String POSSIBLE_LLM_TOOL_NAME_CHANGE_WARNING_START = "LLM may have adapted the tool name '";
	private static final String POSSIBLE_LLM_TOOL_NAME_CHANGE_WARNING_END
			= "', especially if the name was truncated due to length limits. If this is the case, you can customize the prefixing and processing logic using McpToolNamePrefixGenerator";

	// @formatter:on

	/**
	 * Default cap applied to every tool name unless overridden via
	 * {@link Builder#maxCallsPerTool(String, int)}, exempted via
	 * {@link Builder#excludeToolFromLimit(String)}, or disabled entirely via
	 * {@link Builder#unlimitedCallsPerTool()}. Generous enough for legitimate iterative
	 * tool use (pagination, retries) while still catching a runaway loop long before it
	 * becomes expensive.
	 */
	public static final int DEFAULT_MAX_CALLS_PER_TOOL = 40;

	/**
	 * Default cap on the total number of tool calls, across all tools combined, allowed
	 * within a turn, unless disabled entirely via
	 * {@link Builder#unlimitedTotalToolCalls()}.
	 */
	public static final int DEFAULT_MAX_TOTAL_TOOL_CALLS = 150;

	private final ObservationRegistry observationRegistry;

	private final ToolCallbackResolver toolCallbackResolver;

	private final ToolExecutionExceptionProcessor toolExecutionExceptionProcessor;

	private final ToolCallLimits toolCallLimits;

	private final int maxConcurrentToolCalls;

	private final @Nullable Executor toolCallExecutor;

	private final @Nullable Duration concurrentToolCallTimeout;

	/**
	 * Whether a call to a tool that is not part of the request's tool callbacks may still
	 * be executed by resolving it through the {@link ToolCallbackResolver}. When
	 * {@code false} (the default), the tools attached to the request are the only tools
	 * that can be executed.
	 */
	private final boolean resolutionFallbackEnabled;

	/** Which tool calls need a person's confirmation before they run. */
	private final ToolCallConfirmationPolicy toolCallConfirmationPolicy;

	private ToolCallingObservationConvention observationConvention = DEFAULT_OBSERVATION_CONVENTION;

	public DefaultToolCallingManager(ObservationRegistry observationRegistry, ToolCallbackResolver toolCallbackResolver,
			ToolExecutionExceptionProcessor toolExecutionExceptionProcessor) {
		this(observationRegistry, toolCallbackResolver, toolExecutionExceptionProcessor,
				new ToolCallLimits(DEFAULT_MAX_CALLS_PER_TOOL, Map.of(), Set.of(), DEFAULT_MAX_TOTAL_TOOL_CALLS,
						ToolCallLimitBehavior.THROW),
				DEFAULT_RESOLUTION_FALLBACK_ENABLED);
	}

	DefaultToolCallingManager(ObservationRegistry observationRegistry, ToolCallbackResolver toolCallbackResolver,
			ToolExecutionExceptionProcessor toolExecutionExceptionProcessor, ToolCallLimits toolCallLimits) {
		this(observationRegistry, toolCallbackResolver, toolExecutionExceptionProcessor, toolCallLimits,
				DEFAULT_RESOLUTION_FALLBACK_ENABLED);
	}

	/**
	 * Create a {@link DefaultToolCallingManager}.
	 * @param observationRegistry the observation registry
	 * @param toolCallbackResolver the resolver consulted for name-based tool resolution
	 * @param toolExecutionExceptionProcessor the processor for tool execution exceptions
	 * @param toolCallLimits the limits applied to tool calls within a turn
	 * @param resolutionFallbackEnabled whether tools that are not part of the request's
	 * tool callbacks may be resolved and executed via the {@code toolCallbackResolver};
	 * defaults to {@code false} so that the request's tool callbacks bound execution
	 * @since 2.0.1
	 */
	DefaultToolCallingManager(ObservationRegistry observationRegistry, ToolCallbackResolver toolCallbackResolver,
			ToolExecutionExceptionProcessor toolExecutionExceptionProcessor, ToolCallLimits toolCallLimits,
			boolean resolutionFallbackEnabled) {
		this(observationRegistry, toolCallbackResolver, toolExecutionExceptionProcessor, toolCallLimits,
				resolutionFallbackEnabled, ToolCallConfirmationPolicy.fromToolMetadata());
	}

	/**
	 * Create a {@link DefaultToolCallingManager}.
	 * @param observationRegistry the observation registry
	 * @param toolCallbackResolver the resolver consulted for name-based tool resolution
	 * @param toolExecutionExceptionProcessor the processor for tool execution exceptions
	 * @param toolCallLimits the limits applied to tool calls within a turn
	 * @param resolutionFallbackEnabled whether tools that are not part of the request's
	 * tool callbacks may be resolved and executed via the {@code toolCallbackResolver}
	 * @param toolCallConfirmationPolicy which tool calls need a person's confirmation
	 * before they run; see {@link ToolCallDecisions}
	 * @since 2.1.0
	 */
	DefaultToolCallingManager(ObservationRegistry observationRegistry, ToolCallbackResolver toolCallbackResolver,
			ToolExecutionExceptionProcessor toolExecutionExceptionProcessor, ToolCallLimits toolCallLimits,
			boolean resolutionFallbackEnabled, ToolCallConfirmationPolicy toolCallConfirmationPolicy) {
		this(observationRegistry, toolCallbackResolver, toolExecutionExceptionProcessor, toolCallLimits,
				resolutionFallbackEnabled, toolCallConfirmationPolicy, 1, null, null);
	}

	DefaultToolCallingManager(ObservationRegistry observationRegistry, ToolCallbackResolver toolCallbackResolver,
			ToolExecutionExceptionProcessor toolExecutionExceptionProcessor, ToolCallLimits toolCallLimits,
			boolean resolutionFallbackEnabled, ToolCallConfirmationPolicy toolCallConfirmationPolicy,
			int maxConcurrentToolCalls, @Nullable Executor toolCallExecutor,
			@Nullable Duration concurrentToolCallTimeout) {
		Assert.notNull(observationRegistry, "observationRegistry cannot be null");
		Assert.notNull(toolCallbackResolver, "toolCallbackResolver cannot be null");
		Assert.notNull(toolExecutionExceptionProcessor, "toolCallExceptionConverter cannot be null");
		Assert.notNull(toolCallLimits, "toolCallLimits cannot be null");
		Assert.notNull(toolCallConfirmationPolicy, "toolCallConfirmationPolicy cannot be null");
		Assert.isTrue(maxConcurrentToolCalls > 0, "maxConcurrentToolCalls must be greater than 0");
		Assert.isTrue(
				concurrentToolCallTimeout == null
						|| !concurrentToolCallTimeout.isNegative() && !concurrentToolCallTimeout.isZero(),
				"concurrentToolCallTimeout must be greater than zero");

		this.observationRegistry = observationRegistry;
		this.toolCallbackResolver = toolCallbackResolver;
		this.toolExecutionExceptionProcessor = toolExecutionExceptionProcessor;
		this.toolCallLimits = toolCallLimits;
		this.resolutionFallbackEnabled = resolutionFallbackEnabled;
		this.toolCallConfirmationPolicy = toolCallConfirmationPolicy;
		this.maxConcurrentToolCalls = maxConcurrentToolCalls;
		this.toolCallExecutor = toolCallExecutor;
		this.concurrentToolCallTimeout = concurrentToolCallTimeout;
	}

	@Override
	public List<ToolDefinition> resolveToolDefinitions(ToolCallingChatOptions chatOptions) {
		Assert.notNull(chatOptions, "chatOptions cannot be null");

		List<ToolCallback> toolCallbacks = new ArrayList<>(
				!CollectionUtils.isEmpty(chatOptions.getToolCallbacks()) ? chatOptions.getToolCallbacks() : List.of());

		return toolCallbacks.stream().map(ToolCallback::getToolDefinition).toList();
	}

	@Override
	public ToolExecutionResult executeToolCalls(Prompt prompt, ChatResponse chatResponse) {
		return this.doExecuteToolCalls(prompt, chatResponse, null);
	}

	@Override
	public ToolExecutionResult executeToolCalls(Prompt prompt, ChatResponse chatResponse, ToolCallDecisions decisions) {
		Assert.notNull(decisions, "decisions cannot be null");
		return this.doExecuteToolCalls(prompt, chatResponse, decisions);
	}

	private ToolExecutionResult doExecuteToolCalls(Prompt prompt, ChatResponse chatResponse,
			@Nullable ToolCallDecisions decisions) {
		Assert.notNull(prompt, "prompt cannot be null");
		Assert.notNull(chatResponse, "chatResponse cannot be null");

		Optional<Generation> toolCallGeneration = chatResponse.getResults()
			.stream()
			.filter(g -> !CollectionUtils.isEmpty(g.getOutput().getToolCalls()))
			.findFirst();

		if (toolCallGeneration.isEmpty()) {
			throw new IllegalStateException("No tool call requested by the chat model");
		}

		AssistantMessage assistantMessage = toolCallGeneration.get().getOutput();

		ToolContext toolContext = buildToolContext(prompt, assistantMessage);

		InternalToolExecutionResult internalToolExecutionResult = executeToolCall(prompt, assistantMessage, toolContext,
				decisions);

		// A resumed batch may come with the conversation up to and including the reply;
		// the history then holds the reply once
		List<Message> previousMessages = prompt.getInstructions();
		if (endsWith(previousMessages, assistantMessage)) {
			previousMessages = previousMessages.subList(0, previousMessages.size() - 1);
		}
		List<Message> conversationHistory = buildConversationHistoryAfterToolExecution(previousMessages,
				assistantMessage, internalToolExecutionResult.toolResponseMessage());

		return ToolExecutionResult.builder()
			.conversationHistory(conversationHistory)
			.returnDirect(internalToolExecutionResult.returnDirect())
			.build();
	}

	private static ToolContext buildToolContext(Prompt prompt, AssistantMessage assistantMessage) {
		Map<String, Object> toolContextMap = Map.of();

		if (prompt.getOptions() instanceof ToolCallingChatOptions toolCallingChatOptions
				&& !CollectionUtils.isEmpty(toolCallingChatOptions.getToolContext())) {
			toolContextMap = new HashMap<>(toolCallingChatOptions.getToolContext());
		}

		return new ToolContext(toolContextMap);
	}

	/**
	 * Whether the messages end with a reply holding the same tool calls as the message.
	 */
	private static boolean endsWith(List<Message> messages, AssistantMessage assistantMessage) {
		return !messages.isEmpty() && messages.get(messages.size() - 1) instanceof AssistantMessage last
				&& last.getToolCalls().equals(assistantMessage.getToolCalls());
	}

	/**
	 * Execute the tool call and return the response message.
	 */
	private InternalToolExecutionResult executeToolCall(Prompt prompt, AssistantMessage assistantMessage,
			ToolContext toolContext, @Nullable ToolCallDecisions decisions) {
		List<ToolCallback> toolCallbacks = List.of();
		if (prompt.getOptions() instanceof ToolCallingChatOptions toolCallingChatOptions) {
			if (!CollectionUtils.isEmpty(toolCallingChatOptions.getToolCallbacks())) {
				toolCallbacks = toolCallingChatOptions.getToolCallbacks();
			}
		}

		// Before any call runs: a call that needs a person's confirmation pauses the
		// whole batch, unless the decisions cover it
		// Decisions name the calls by key: the id, or the position when there is none
		List<String> toolCallKeys = ToolCallDecisions.toolCallKeys(assistantMessage);
		if (decisions == null) {
			List<String> awaiting = this.getAwaitingConfirmationIds(assistantMessage, toolCallKeys, toolCallbacks);
			if (!awaiting.isEmpty()) {
				throw new ToolCallConfirmationRequiredException(awaiting);
			}
		}
		else {
			checkDecisions(decisions, assistantMessage, toolCallKeys, toolCallbacks);
		}

		if (this.maxConcurrentToolCalls > 1 || this.concurrentToolCallTimeout != null) {
			return executeToolCallsConcurrently(prompt, assistantMessage, toolContext, decisions, toolCallKeys,
					toolCallbacks);
		}

		List<ToolResponseMessage.ToolResponse> toolResponses = new ArrayList<>();

		Boolean returnDirect = null;
		boolean denied = false;

		Map<String, Integer> toolCallCounts = ToolCallLimits.countPriorToolCalls(prompt.getInstructions());
		int totalToolCallCount = toolCallCounts.values().stream().mapToInt(Integer::intValue).sum();

		List<AssistantMessage.ToolCall> toolCalls = assistantMessage.getToolCalls();
		for (int i = 0; i < toolCalls.size(); i++) {

			AssistantMessage.ToolCall toolCall = toolCalls.get(i);
			String toolName = toolCall.name();

			ToolCallDecision decision = (decisions != null) ? decisions.decisionOn(toolCallKeys.get(i)) : null;
			if (decision != null && !decision.allowed()) {
				// A denied call does not run; the model receives the decision's message
				toolResponses
					.add(new ToolResponseMessage.ToolResponse(toolCall.id(), toolName, decision.denyMessage()));
				denied = true;
				continue;
			}

			if (logger.isDebugEnabled()) {
				logger.debug("Executing tool call: " + toolCall.name());
			}

			totalToolCallCount++;
			int toolCallCount = toolCallCounts.merge(toolName, 1, Integer::sum);

			ToolCallLimits.Breach limitBreach = this.toolCallLimits.check(toolName, toolCallCount, totalToolCallCount);
			if (limitBreach != null) {
				toolResponses.add(new ToolResponseMessage.ToolResponse(toolCall.id(), toolName, limitBreach.message()));

				if (this.toolCallLimits.onLimitExceeded() == ToolCallLimitBehavior.THROW) {
					ToolResponseMessage partialToolResponseMessage = ToolResponseMessage.builder()
						.responses(toolResponses)
						.build();
					List<Message> partialConversationHistory = buildConversationHistoryAfterToolExecution(
							prompt.getInstructions(), assistantMessage, partialToolResponseMessage);
					ToolExecutionResult partialToolExecutionResult = ToolExecutionResult.builder()
						.conversationHistory(partialConversationHistory)
						.returnDirect(Objects.requireNonNullElse(returnDirect, false))
						.build();
					throw new ToolCallLimitExceededException(limitBreach.toolName(), limitBreach.limit(),
							partialToolExecutionResult);
				}

				// ToolCallLimitBehavior.RETURN_ERROR_RESPONSE: skip invoking this tool
				// call but keep processing the rest of the batch.
				continue;
			}

			String toolInputArguments = toolCall.arguments();

			// Handle the possible null parameter situation in streaming mode.
			final String finalToolInputArguments;
			if (!StringUtils.hasText(toolInputArguments)) {
				if (logger.isWarnEnabled()) {
					logger.warn("Tool call arguments are null or empty for tool: " + toolName
							+ ". Using empty JSON object as default.");
				}
				finalToolInputArguments = "{}";
			}
			else {
				finalToolInputArguments = toolInputArguments;
			}

			ToolCallback toolCallback = this.resolveToolCallback(toolCallbacks, toolName);

			if (toolCallback == null) {
				if (logger.isWarnEnabled()) {
					logger.warn(POSSIBLE_LLM_TOOL_NAME_CHANGE_WARNING_START + toolName
							+ POSSIBLE_LLM_TOOL_NAME_CHANGE_WARNING_END);
				}
				throw new IllegalStateException("No ToolCallback found for tool name: " + toolName);
			}

			if (returnDirect == null) {
				returnDirect = toolCallback.getToolMetadata().returnDirect();
			}
			else {
				returnDirect = returnDirect && toolCallback.getToolMetadata().returnDirect();
			}

			// In streaming/reactive mode the parent observation is propagated through the
			// Reactor context captured in ToolCallReactiveContextHolder. In blocking mode
			// that holder is never populated, so fall back to the observation currently
			// in scope on the calling thread to keep the observation hierarchy intact.
			Observation parent = ToolCallReactiveContextHolder.getContext()
				.getOrDefault(ObservationThreadLocalAccessor.KEY, this.observationRegistry.getCurrentObservation());

			ToolCallingObservationContext observationContext = ToolCallingObservationContext.builder()
				.toolDefinition(toolCallback.getToolDefinition())
				.toolMetadata(toolCallback.getToolMetadata())
				.toolCallId(toolCall.id())
				.toolType(toolCall.type())
				.toolCallArguments(finalToolInputArguments)
				.build();

			String toolCallResult = ToolCallingObservationDocumentation.TOOL_CALL
				.observation(this.observationConvention, DEFAULT_OBSERVATION_CONVENTION, () -> observationContext,
						this.observationRegistry)
				.parentObservation(parent)
				.observe(() -> {
					String toolResult;
					try {
						toolResult = toolCallback.call(finalToolInputArguments, toolContext);
					}
					catch (ToolExecutionException ex) {
						toolResult = this.toolExecutionExceptionProcessor.process(ex);
					}
					observationContext.setToolCallResult(toolResult);
					return toolResult;
				});

			toolResponses.add(new ToolResponseMessage.ToolResponse(toolCall.id(), toolName,
					toolCallResult != null ? toolCallResult : ""));
		}

		// Straight back to the caller only when every call ran and asked for it
		return new InternalToolExecutionResult(ToolResponseMessage.builder().responses(toolResponses).build(),
				Objects.requireNonNullElse(returnDirect, false) && !denied);
	}

	private InternalToolExecutionResult executeToolCallsConcurrently(Prompt prompt, AssistantMessage assistantMessage,
			ToolContext toolContext, @Nullable ToolCallDecisions decisions, List<String> toolCallKeys,
			List<ToolCallback> toolCallbacks) {
		List<ToolResponseMessage.ToolResponse> responsesByIndex = new ArrayList<>();
		for (int i = 0; i < assistantMessage.getToolCalls().size(); i++) {
			responsesByIndex.add(null);
		}

		List<ConcurrentToolCall> toolCallsToExecute = new ArrayList<>();
		Boolean returnDirect = null;
		boolean denied = false;

		Map<String, Integer> toolCallCounts = ToolCallLimits.countPriorToolCalls(prompt.getInstructions());
		int totalToolCallCount = toolCallCounts.values().stream().mapToInt(Integer::intValue).sum();
		List<AssistantMessage.ToolCall> toolCalls = assistantMessage.getToolCalls();

		for (int i = 0; i < toolCalls.size(); i++) {
			AssistantMessage.ToolCall toolCall = toolCalls.get(i);
			String toolName = toolCall.name();

			ToolCallDecision decision = (decisions != null) ? decisions.decisionOn(toolCallKeys.get(i)) : null;
			if (decision != null && !decision.allowed()) {
				responsesByIndex.set(i,
						new ToolResponseMessage.ToolResponse(toolCall.id(), toolName, decision.denyMessage()));
				denied = true;
				continue;
			}

			totalToolCallCount++;
			int toolCallCount = toolCallCounts.merge(toolName, 1, Integer::sum);
			ToolCallLimits.Breach limitBreach = this.toolCallLimits.check(toolName, toolCallCount, totalToolCallCount);
			if (limitBreach != null) {
				responsesByIndex.set(i,
						new ToolResponseMessage.ToolResponse(toolCall.id(), toolName, limitBreach.message()));
				if (this.toolCallLimits.onLimitExceeded() == ToolCallLimitBehavior.THROW) {
					executeConcurrentToolCalls(toolCallsToExecute, responsesByIndex);
					ToolResponseMessage partialToolResponseMessage = ToolResponseMessage.builder()
						.responses(compactToolResponses(responsesByIndex))
						.build();
					List<Message> partialConversationHistory = buildConversationHistoryAfterToolExecution(
							prompt.getInstructions(), assistantMessage, partialToolResponseMessage);
					ToolExecutionResult partialToolExecutionResult = ToolExecutionResult.builder()
						.conversationHistory(partialConversationHistory)
						.returnDirect(Objects.requireNonNullElse(returnDirect, false))
						.build();
					throw new ToolCallLimitExceededException(limitBreach.toolName(), limitBreach.limit(),
							partialToolExecutionResult);
				}
				continue;
			}

			String toolInputArguments = toolCall.arguments();
			final String finalToolInputArguments;
			if (!StringUtils.hasText(toolInputArguments)) {
				if (logger.isWarnEnabled()) {
					logger.warn("Tool call arguments are null or empty for tool: " + toolName
							+ ". Using empty JSON object as default.");
				}
				finalToolInputArguments = "{}";
			}
			else {
				finalToolInputArguments = toolInputArguments;
			}

			ToolCallback toolCallback = this.resolveToolCallback(toolCallbacks, toolName);
			if (toolCallback == null) {
				executeConcurrentToolCalls(toolCallsToExecute, responsesByIndex);
				if (logger.isWarnEnabled()) {
					logger.warn(POSSIBLE_LLM_TOOL_NAME_CHANGE_WARNING_START + toolName
							+ POSSIBLE_LLM_TOOL_NAME_CHANGE_WARNING_END);
				}
				throw new IllegalStateException("No ToolCallback found for tool name: " + toolName);
			}

			if (returnDirect == null) {
				returnDirect = toolCallback.getToolMetadata().returnDirect();
			}
			else {
				returnDirect = returnDirect && toolCallback.getToolMetadata().returnDirect();
			}

			Observation parent = ToolCallReactiveContextHolder.getContext()
				.getOrDefault(ObservationThreadLocalAccessor.KEY, this.observationRegistry.getCurrentObservation());
			ToolCallingObservationContext observationContext = ToolCallingObservationContext.builder()
				.toolDefinition(toolCallback.getToolDefinition())
				.toolMetadata(toolCallback.getToolMetadata())
				.toolCallId(toolCall.id())
				.toolType(toolCall.type())
				.toolCallArguments(finalToolInputArguments)
				.build();
			toolCallsToExecute.add(new ConcurrentToolCall(i, toolName, toolCallback, observationContext,
					finalToolInputArguments, toolContext, parent));
		}

		executeConcurrentToolCalls(toolCallsToExecute, responsesByIndex);
		return new InternalToolExecutionResult(
				ToolResponseMessage.builder().responses(compactToolResponses(responsesByIndex)).build(),
				Objects.requireNonNullElse(returnDirect, false) && !denied);
	}

	private static List<ToolResponseMessage.ToolResponse> compactToolResponses(
			List<ToolResponseMessage.ToolResponse> responsesByIndex) {
		List<ToolResponseMessage.ToolResponse> responses = new ArrayList<>();
		for (ToolResponseMessage.ToolResponse response : responsesByIndex) {
			if (response != null) {
				responses.add(response);
			}
		}
		return responses;
	}

	private void executeConcurrentToolCalls(List<ConcurrentToolCall> toolCalls,
			List<ToolResponseMessage.ToolResponse> responsesByIndex) {
		if (toolCalls.isEmpty()) {
			return;
		}

		ForkJoinPool ownedPool = null;
		Executor executor = this.toolCallExecutor;
		if (executor == null) {
			ownedPool = new ForkJoinPool(this.maxConcurrentToolCalls);
			executor = ownedPool;
		}

		CompletionService<ConcurrentToolResult> completionService = new ExecutorCompletionService<>(executor);
		Map<Future<ConcurrentToolResult>, ConcurrentToolCall> inFlight = new HashMap<>();
		long timeoutNanos = this.concurrentToolCallTimeout != null ? this.concurrentToolCallTimeout.toNanos() : 0;
		long startNanos = System.nanoTime();
		try {
			int nextToSubmit = 0;
			int window = Math.min(this.maxConcurrentToolCalls, toolCalls.size());
			for (int submitted = 0; submitted < window; submitted++) {
				ConcurrentToolCall toolCall = toolCalls.get(nextToSubmit++);
				Future<ConcurrentToolResult> future = completionService
					.submit(() -> executeConcurrentToolCall(toolCall));
				inFlight.put(future, toolCall);
			}

			while (!inFlight.isEmpty()) {
				Future<ConcurrentToolResult> future;
				if (this.concurrentToolCallTimeout != null) {
					long remainingNanos = timeoutNanos - (System.nanoTime() - startNanos);
					future = remainingNanos > 0 ? completionService.poll(remainingNanos, TimeUnit.NANOSECONDS) : null;
					if (future == null) {
						throw new IllegalStateException(
								"Tool call batch timed out after " + this.concurrentToolCallTimeout);
					}
				}
				else {
					future = completionService.take();
				}

				inFlight.remove(future);
				ConcurrentToolResult completed = getFutureResult(future);
				responsesByIndex.set(completed.index(), new ToolResponseMessage.ToolResponse(completed.toolCallId(),
						completed.toolName(), completed.result() != null ? completed.result() : ""));

				if (nextToSubmit < toolCalls.size()) {
					ConcurrentToolCall toolCall = toolCalls.get(nextToSubmit++);
					Future<ConcurrentToolResult> nextFuture = completionService
						.submit(() -> executeConcurrentToolCall(toolCall));
					inFlight.put(nextFuture, toolCall);
				}
			}
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("Interrupted while waiting for concurrent tool calls", ex);
		}
		finally {
			for (Future<ConcurrentToolResult> future : inFlight.keySet()) {
				future.cancel(true);
			}
			if (ownedPool != null) {
				ownedPool.shutdownNow();
			}
		}
	}

	private ConcurrentToolResult executeConcurrentToolCall(ConcurrentToolCall toolCall) {
		String toolCallResult = ToolCallingObservationDocumentation.TOOL_CALL
			.observation(this.observationConvention, DEFAULT_OBSERVATION_CONVENTION,
					() -> toolCall.observationContext(), this.observationRegistry)
			.parentObservation(toolCall.parent())
			.observe(() -> {
				String result;
				try {
					result = toolCall.toolCallback().call(toolCall.arguments(), toolCall.toolContext());
				}
				catch (ToolExecutionException ex) {
					result = this.toolExecutionExceptionProcessor.process(ex);
				}
				toolCall.observationContext().setToolCallResult(result);
				return result;
			});
		return new ConcurrentToolResult(toolCall.index(), toolCall.observationContext().getToolCallId(),
				toolCall.toolName(), toolCallResult != null ? toolCallResult : "");
	}

	private static ConcurrentToolResult getFutureResult(Future<ConcurrentToolResult> future) {
		try {
			return future.get();
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("Interrupted while retrieving a concurrent tool-call result", ex);
		}
		catch (ExecutionException ex) {
			Throwable cause = ex.getCause();
			if (cause instanceof RuntimeException runtimeException) {
				throw runtimeException;
			}
			if (cause instanceof Error error) {
				throw error;
			}
			throw new IllegalStateException("Concurrent tool call failed", cause);
		}
	}

	/**
	 * The keys of the calls that need a person's confirmation before they run, in the
	 * order the model asked for them. The policy sees the metadata of the tool the call
	 * would run with, or {@code null} when the manager has none for it.
	 */
	private List<String> getAwaitingConfirmationIds(AssistantMessage assistantMessage, List<String> toolCallKeys,
			List<ToolCallback> toolCallbacks) {
		List<AssistantMessage.ToolCall> toolCalls = assistantMessage.getToolCalls();
		List<String> awaiting = new ArrayList<>();
		for (int i = 0; i < toolCalls.size(); i++) {
			AssistantMessage.ToolCall toolCall = toolCalls.get(i);
			ToolCallback toolCallback = this.resolveToolCallback(toolCallbacks, toolCall.name());
			ToolMetadata toolMetadata = (toolCallback != null) ? toolCallback.getToolMetadata() : null;
			if (this.toolCallConfirmationPolicy.requiresConfirmation(toolCall, toolMetadata)) {
				awaiting.add(toolCallKeys.get(i));
			}
		}
		return awaiting;
	}

	/**
	 * Every call of the reply needs a decision, so the policy is never re-evaluated when
	 * a paused batch resumes, and an allowed call runs only with a tool the prompt
	 * carries, never with one resolved by name.
	 */
	private static void checkDecisions(ToolCallDecisions decisions, AssistantMessage assistantMessage,
			List<String> toolCallKeys, List<ToolCallback> toolCallbacks) {
		Set<String> assistantToolCallIds = new LinkedHashSet<>(toolCallKeys);
		for (ToolCallDecision decision : decisions.decisions()) {
			Assert.isTrue(assistantToolCallIds.contains(decision.toolCallId()), () -> "No tool call has the key '"
					+ decision.toolCallId() + "'; the reply's tool call keys: " + assistantToolCallIds);
		}
		Set<String> missing = new LinkedHashSet<>(assistantToolCallIds);
		decisions.decisions().forEach(decision -> missing.remove(decision.toolCallId()));
		Assert.isTrue(missing.isEmpty(), () -> "Every tool call of the reply needs a decision; missing: " + missing);
		List<AssistantMessage.ToolCall> toolCalls = assistantMessage.getToolCalls();
		for (int i = 0; i < toolCalls.size(); i++) {
			AssistantMessage.ToolCall toolCall = toolCalls.get(i);
			ToolCallDecision decision = decisions.decisionOn(toolCallKeys.get(i));
			if (decision != null && decision.allowed() && findToolCallback(toolCallbacks, toolCall.name()) == null) {
				throw new IllegalArgumentException(
						"The prompt does not carry the tool '" + toolCall.name() + "' of the allowed call '"
								+ toolCallKeys.get(i) + "'; an allowed call runs only with a tool of the prompt");
			}
		}
	}

	/**
	 * The prompt's callback for the tool or, when the fallback is enabled, the
	 * resolver's.
	 */
	private @Nullable ToolCallback resolveToolCallback(List<ToolCallback> toolCallbacks, String toolName) {
		ToolCallback toolCallback = findToolCallback(toolCallbacks, toolName);
		if (toolCallback == null && this.resolutionFallbackEnabled) {
			return this.toolCallbackResolver.resolve(toolName);
		}
		return toolCallback;
	}

	private static @Nullable ToolCallback findToolCallback(List<ToolCallback> toolCallbacks, String toolName) {
		return toolCallbacks.stream()
			.filter(tool -> toolName.equals(tool.getToolDefinition().name()))
			.findFirst()
			.orElse(null);
	}

	private List<Message> buildConversationHistoryAfterToolExecution(List<Message> previousMessages,
			AssistantMessage assistantMessage, ToolResponseMessage toolResponseMessage) {
		List<Message> messages = new ArrayList<>(previousMessages);
		messages.add(assistantMessage);
		messages.add(toolResponseMessage);
		return messages;
	}

	public void setObservationConvention(ToolCallingObservationConvention observationConvention) {
		this.observationConvention = observationConvention;
	}

	public static Builder builder() {
		return new Builder();
	}

	private record InternalToolExecutionResult(ToolResponseMessage toolResponseMessage, boolean returnDirect) {
	}

	public final static class Builder {

		private ObservationRegistry observationRegistry = DEFAULT_OBSERVATION_REGISTRY;

		private ToolCallbackResolver toolCallbackResolver = DEFAULT_TOOL_CALLBACK_RESOLVER;

		private ToolExecutionExceptionProcessor toolExecutionExceptionProcessor = DEFAULT_TOOL_EXECUTION_EXCEPTION_PROCESSOR;

		private int defaultMaxCallsPerTool = DEFAULT_MAX_CALLS_PER_TOOL;

		private final Map<String, Integer> maxCallsPerTool = new HashMap<>();

		private final Set<String> toolsExcludedFromLimit = new HashSet<>();

		private int maxTotalToolCalls = DEFAULT_MAX_TOTAL_TOOL_CALLS;

		private int maxConcurrentToolCalls = 1;

		private @Nullable Executor toolCallExecutor;

		private @Nullable Duration concurrentToolCallTimeout;

		private ToolCallLimitBehavior onLimitExceeded = ToolCallLimitBehavior.THROW;

		private boolean resolutionFallbackEnabled = DEFAULT_RESOLUTION_FALLBACK_ENABLED;

		private ToolCallConfirmationPolicy toolCallConfirmationPolicy = ToolCallConfirmationPolicy.fromToolMetadata();

		private Builder() {
		}

		public Builder observationRegistry(ObservationRegistry observationRegistry) {
			this.observationRegistry = observationRegistry;
			return this;
		}

		public Builder toolCallbackResolver(ToolCallbackResolver toolCallbackResolver) {
			this.toolCallbackResolver = toolCallbackResolver;
			return this;
		}

		public Builder toolExecutionExceptionProcessor(
				ToolExecutionExceptionProcessor toolExecutionExceptionProcessor) {
			this.toolExecutionExceptionProcessor = toolExecutionExceptionProcessor;
			return this;
		}

		/**
		 * Default maximum number of times any single tool can be called within a turn,
		 * unless overridden for a specific tool name via
		 * {@link #maxCallsPerTool(String, int)} or exempted via
		 * {@link #excludeToolFromLimit(String)}. Defaults to
		 * {@link DefaultToolCallingManager#DEFAULT_MAX_CALLS_PER_TOOL}; call
		 * {@link #unlimitedCallsPerTool()} to disable this limit entirely.
		 */
		public Builder maxCallsPerTool(int maxCallsPerTool) {
			Assert.isTrue(maxCallsPerTool > 0, "maxCallsPerTool must be greater than 0");
			this.defaultMaxCallsPerTool = maxCallsPerTool;
			return this;
		}

		/**
		 * Disable the per-tool call limit entirely, undoing {@link #maxCallsPerTool(int)}
		 * (or the {@link DefaultToolCallingManager#DEFAULT_MAX_CALLS_PER_TOOL} default),
		 * so that, absent a specific {@link #maxCallsPerTool(String, int)} override, any
		 * tool can be called an unlimited number of times.
		 */
		public Builder unlimitedCallsPerTool() {
			this.defaultMaxCallsPerTool = ToolCallLimits.NO_LIMIT;
			return this;
		}

		/**
		 * Maximum number of times the named tool can be called within a turn, overriding
		 * the default set via {@link #maxCallsPerTool(int)} for that tool only.
		 */
		public Builder maxCallsPerTool(String toolName, int maxCallsPerTool) {
			Assert.hasText(toolName, "toolName cannot be null or empty");
			Assert.isTrue(maxCallsPerTool > 0, "maxCallsPerTool must be greater than 0");
			this.maxCallsPerTool.put(toolName, maxCallsPerTool);
			this.toolsExcludedFromLimit.remove(toolName);
			return this;
		}

		/**
		 * Exempt the named tool from the per-tool call limit, so it can be called an
		 * unlimited number of times regardless of {@link #maxCallsPerTool(int)} or a
		 * prior {@link #maxCallsPerTool(String, int)} override for that tool. Calls to
		 * this tool still count toward {@link #maxTotalToolCalls(int)}.
		 */
		public Builder excludeToolFromLimit(String toolName) {
			Assert.hasText(toolName, "toolName cannot be null or empty");
			this.toolsExcludedFromLimit.add(toolName);
			this.maxCallsPerTool.remove(toolName);
			return this;
		}

		/**
		 * Maximum number of tool calls, across all tools combined, allowed within a turn.
		 * Defaults to {@link DefaultToolCallingManager#DEFAULT_MAX_TOTAL_TOOL_CALLS};
		 * call {@link #unlimitedTotalToolCalls()} to disable this limit entirely.
		 */
		public Builder maxTotalToolCalls(int maxTotalToolCalls) {
			Assert.isTrue(maxTotalToolCalls > 0, "maxTotalToolCalls must be greater than 0");
			this.maxTotalToolCalls = maxTotalToolCalls;
			return this;
		}

		/**
		 * Disable the total tool call limit entirely, undoing
		 * {@link #maxTotalToolCalls(int)} (or the
		 * {@link DefaultToolCallingManager#DEFAULT_MAX_TOTAL_TOOL_CALLS} default).
		 */
		public Builder unlimitedTotalToolCalls() {
			this.maxTotalToolCalls = ToolCallLimits.NO_LIMIT;
			return this;
		}

		/**
		 * What to do when a configured limit is exceeded. Defaults to
		 * {@link ToolCallLimitBehavior#THROW}.
		 */
		public Builder onLimitExceeded(ToolCallLimitBehavior onLimitExceeded) {
			Assert.notNull(onLimitExceeded, "onLimitExceeded cannot be null");
			this.onLimitExceeded = onLimitExceeded;
			return this;
		}

		/**
		 * Whether a call to a tool that is not part of the request's tool callbacks may
		 * still be executed by resolving it through the {@link ToolCallbackResolver}.
		 * Defaults to {@code false}, so that the tools attached to a request bound what
		 * can be executed for that request.
		 * @param resolutionFallbackEnabled {@code true} to allow name-based resolution of
		 * tools absent from the request via the resolver
		 * @since 2.0.1
		 */
		public Builder resolutionFallbackEnabled(boolean resolutionFallbackEnabled) {
			this.resolutionFallbackEnabled = resolutionFallbackEnabled;
			return this;
		}

		/**
		 * Which tool calls need a person's confirmation before they run. The manager
		 * refuses to run such a call without a decision for it, by throwing
		 * {@link ToolCallConfirmationRequiredException} before any call of the batch
		 * runs; see {@link ToolCallDecisions}. Defaults to
		 * {@link ToolCallConfirmationPolicy#fromToolMetadata()}: the calls of tools
		 * marked {@code requiresConfirmation}.
		 * @param toolCallConfirmationPolicy the policy
		 * @since 2.1.0
		 */
		public Builder toolCallConfirmationPolicy(ToolCallConfirmationPolicy toolCallConfirmationPolicy) {
			Assert.notNull(toolCallConfirmationPolicy, "toolCallConfirmationPolicy cannot be null");
			this.toolCallConfirmationPolicy = toolCallConfirmationPolicy;
			return this;
		}

		public DefaultToolCallingManager build() {
			ToolCallLimits toolCallLimits = new ToolCallLimits(this.defaultMaxCallsPerTool, this.maxCallsPerTool,
					this.toolsExcludedFromLimit, this.maxTotalToolCalls, this.onLimitExceeded);
			return new DefaultToolCallingManager(this.observationRegistry, this.toolCallbackResolver,
					this.toolExecutionExceptionProcessor, toolCallLimits, this.resolutionFallbackEnabled,
					this.toolCallConfirmationPolicy, this.maxConcurrentToolCalls, this.toolCallExecutor,
					this.concurrentToolCallTimeout);
		}

		/**
		 * Maximum number of tool calls this manager may execute concurrently for one
		 * assistant message. Defaults to {@code 1}, preserving sequential execution. Set
		 * a value greater than one only when callbacks in a batch are independent and
		 * safe to invoke concurrently. A custom shared executor can additionally bound
		 * execution across multiple concurrent requests.
		 * @param maxConcurrentToolCalls the per-message concurrency limit
		 * @return this builder
		 */
		public Builder maxConcurrentToolCalls(int maxConcurrentToolCalls) {
			Assert.isTrue(maxConcurrentToolCalls > 0, "maxConcurrentToolCalls must be greater than 0");
			this.maxConcurrentToolCalls = maxConcurrentToolCalls;
			return this;
		}

		/**
		 * Executor used for concurrent tool callbacks. When omitted, the manager creates
		 * a bounded executor for each concurrent batch. Supply an application-managed,
		 * shared executor to impose a process-wide resource limit; its lifecycle remains
		 * the application's responsibility.
		 * @param toolCallExecutor the executor
		 * @return this builder
		 */
		public Builder toolCallExecutor(Executor toolCallExecutor) {
			Assert.notNull(toolCallExecutor, "toolCallExecutor cannot be null");
			this.toolCallExecutor = toolCallExecutor;
			return this;
		}

		/**
		 * Maximum time to wait for completion of a concurrent tool-call batch. On
		 * timeout, outstanding futures are cancelled and an {@link IllegalStateException}
		 * is thrown. Callbacks should respond to interruption for cancellation to stop
		 * their work promptly.
		 * @param concurrentToolCallTimeout positive batch timeout
		 * @return this builder
		 */
		public Builder concurrentToolCallTimeout(Duration concurrentToolCallTimeout) {
			Assert.notNull(concurrentToolCallTimeout, "concurrentToolCallTimeout cannot be null");
			Assert.isTrue(!concurrentToolCallTimeout.isNegative() && !concurrentToolCallTimeout.isZero(),
					"concurrentToolCallTimeout must be greater than zero");
			this.concurrentToolCallTimeout = concurrentToolCallTimeout;
			return this;
		}

	}

	private record ConcurrentToolCall(int index, String toolName, ToolCallback toolCallback,
			ToolCallingObservationContext observationContext, String arguments, ToolContext toolContext,
			@Nullable Observation parent) {
	}

	private record ConcurrentToolResult(int index, String toolCallId, String toolName, String result) {
	}

}
