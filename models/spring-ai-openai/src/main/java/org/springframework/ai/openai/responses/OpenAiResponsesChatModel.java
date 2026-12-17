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

package org.springframework.ai.openai.responses;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import com.openai.client.OpenAIClient;
import com.openai.client.OpenAIClientAsync;
import com.openai.core.ObjectMappers;
import com.openai.core.RequestOptions;
import com.openai.core.http.AsyncStreamResponse;
import com.openai.models.responses.Response;
import com.openai.models.responses.ResponseCreateParams;
import com.openai.models.responses.ResponseStatus;
import com.openai.models.responses.ResponseStreamEvent;
import com.openai.models.responses.ResponseToolSearchCall;
import com.openai.models.responses.ResponseToolSearchOutputItemParam;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import io.micrometer.observation.contextpropagation.ObservationThreadLocalAccessor;
import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.part.MessagePart;
import org.springframework.ai.chat.messages.part.UnknownPart;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.model.MessageAggregator;
import org.springframework.ai.chat.observation.ChatModelObservationContext;
import org.springframework.ai.chat.observation.ChatModelObservationConvention;
import org.springframework.ai.chat.observation.ChatModelObservationDocumentation;
import org.springframework.ai.chat.observation.DefaultChatModelObservationConvention;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.observation.conventions.AiProvider;
import org.springframework.ai.openai.AbstractOpenAiOptions;
import org.springframework.ai.openai.http.okhttp.OpenAiHttpClientBuilderCustomizer;
import org.springframework.ai.openai.setup.OpenAiSetup;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.util.Assert;

/**
 * A {@link ChatModel} backed by OpenAI's Responses API ({@code /v1/responses}), the
 * endpoint where new OpenAI capability lands. Notably, it is the only way to combine
 * reasoning with tool calling on GPT-5.4 and later, which Chat Completions no longer
 * supports.
 * <p>
 * This model is <strong>stateless</strong>. Every call sends the whole {@link Prompt};
 * OpenAI is never asked to remember the conversation, so
 * {@link org.springframework.ai.chat.memory.ChatMemory ChatMemory}, advisors, RAG all
 * keep working exactly as they do with {@code OpenAiChatModel}. The stateful modes are
 * not supported.
 * <p>
 * Like {@code OpenAiChatModel} since 2.0.0, this model runs no function tool loop:
 * multi-round function calling belongs to {@code ToolCallingAdvisor}. When client tool
 * search is configured, this model continues search calls to obtain the tool definitions
 * before returning any function calls to the advisor.
 * <p>
 * Known limitations: audio input and output, {@code n}, stop sequences, frequency and
 * presence penalties, {@code seed} and {@code logit_bias} have no equivalent here; many
 * OpenAI-compatible backends implement {@code /v1/chat/completions} but not
 * {@code /v1/responses}; and reasoning continuity across turns depends on the chat memory
 * repository in use, since none of them persists
 * {@link org.springframework.ai.chat.messages.part.MessagePart message parts} yet - see
 * the reference documentation for the details.
 *
 * @author Dimitar Proynov
 * @since 2.1.0
 * @see org.springframework.ai.openai.OpenAiChatModel
 */
public final class OpenAiResponsesChatModel implements ChatModel {

	private static final ChatModelObservationConvention DEFAULT_OBSERVATION_CONVENTION = new DefaultChatModelObservationConvention();

	private static final int MAX_TOOL_SEARCH_ROUNDS = 8;

	private final OpenAIClient openAiClient;

	private final OpenAIClientAsync openAiClientAsync;

	private final OpenAiResponsesChatOptions options;

	private final ObservationRegistry observationRegistry;

	private final ToolCallingManager toolCallingManager;

	private ChatModelObservationConvention observationConvention = DEFAULT_OBSERVATION_CONVENTION;

	private OpenAiResponsesChatModel(OpenAIClient openAiClient, OpenAIClientAsync openAiClientAsync,
			OpenAiResponsesChatOptions options, ObservationRegistry observationRegistry,
			ToolCallingManager toolCallingManager) {
		this.openAiClient = openAiClient;
		this.openAiClientAsync = openAiClientAsync;
		this.options = options;
		this.observationRegistry = observationRegistry;
		this.toolCallingManager = toolCallingManager;
	}

	public static Builder builder() {
		return new Builder();
	}

	@Override
	public OpenAiResponsesChatOptions getOptions() {
		return this.options;
	}

	@Override
	public ChatResponse call(Prompt prompt) {
		warnUnsupportedOptions(prompt.getOptions());
		Prompt requestPrompt = buildRequestPrompt(prompt);

		RequestOptions requestOptions = buildRequestOptions(requestPrompt);

		ChatModelObservationContext observationContext = ChatModelObservationContext.builder()
			.prompt(requestPrompt)
			.provider(AiProvider.OPENAI.value())
			.build();

		return ChatModelObservationDocumentation.CHAT_MODEL_OPERATION
			.observation(this.observationConvention, DEFAULT_OBSERVATION_CONVENTION, () -> observationContext,
					this.observationRegistry)
			.observe(() -> {
				ChatResponse chatResponse = callWithClientSearch(requestPrompt, requestOptions);

				observationContext.setResponse(chatResponse);
				return chatResponse;
			});
	}

	private ChatResponse callWithClientSearch(Prompt prompt, RequestOptions requestOptions) {
		OpenAiResponsesChatOptions chatOptions = (OpenAiResponsesChatOptions) prompt.getOptions();
		Assert.state(chatOptions != null, "Prompt options must be OpenAiResponsesChatOptions");
		List<MessagePart> searchTranscript = new ArrayList<>();
		UsageTotals previousUsage = UsageTotals.ZERO;
		Prompt currentPrompt = prompt;
		for (int round = 0; round <= MAX_TOOL_SEARCH_ROUNDS; round++) {
			ResponseCreateParams request = ResponsesRequestBuilder.build(currentPrompt, this.toolCallingManager);
			Response response = this.openAiClient.responses().create(request, requestOptions);
			if (isFailed(response)) {
				throw ResponsesItemMapper.failure(response);
			}
			Generation generation = ResponsesItemMapper.toGeneration(response);
			List<ResponseToolSearchCall> searchCalls = response.output()
				.stream()
				.flatMap(item -> item.toolSearchCall().stream())
				.filter(call -> ResponseToolSearchCall.Execution.CLIENT.equals(call.execution()))
				.toList();
			if (searchCalls.isEmpty() || chatOptions.getClientToolSearchHandler() == null) {
				List<MessagePart> parts = new ArrayList<>(searchTranscript);
				parts.addAll(generation.getOutput().getParts());
				Generation result = searchTranscript.isEmpty() ? generation
						: new Generation(AssistantMessage.builder().parts(parts).build(), generation.getMetadata());
				Usage usage = ResponsesItemMapper.toUsage(response);
				ChatResponseMetadata metadata = ResponsesItemMapper.toResponseMetadata(response, usage);
				if (!searchTranscript.isEmpty()) {
					metadata = withAccumulatedUsage(metadata, previousUsage);
				}
				return new ChatResponse(List.of(result), metadata);
			}
			if (round == MAX_TOOL_SEARCH_ROUNDS) {
				throw new IllegalStateException("Exceeded " + MAX_TOOL_SEARCH_ROUNDS + " client tool search rounds");
			}
			searchTranscript.addAll(generation.getOutput().getParts());
			Usage roundUsage = ResponsesItemMapper.toUsage(response);
			previousUsage = previousUsage.add(roundUsage);
			for (ResponseToolSearchCall searchCall : searchCalls) {
				searchTranscript.add(searchOutputPart(searchCall, chatOptions));
			}
			List<Message> history = new ArrayList<>(prompt.getInstructions());
			history.add(AssistantMessage.builder().parts(searchTranscript).build());
			currentPrompt = new Prompt(history, chatOptions);
		}
		throw new IllegalStateException("Unreachable client tool search state");
	}

	private UnknownPart searchOutputPart(ResponseToolSearchCall searchCall, OpenAiResponsesChatOptions options) {
		String callId = searchCall.callId()
			.orElseThrow(() -> new IllegalStateException("Client tool search call is missing call_id"));
		ClientToolSearchHandler handler = Objects.requireNonNull(options.getClientToolSearchHandler());
		List<String> selectedNames = handler.search(ResponsesItemMapper.toJson(searchCall._arguments()));
		Assert.notNull(selectedNames, "Client tool search must return a list of tool names");
		Set<String> selected = new LinkedHashSet<>(selectedNames);
		var definitions = this.toolCallingManager.resolveToolDefinitions(options)
			.stream()
			.collect(Collectors.toMap(ToolDefinition::name, definition -> definition));
		Assert.isTrue(definitions.keySet().containsAll(selected),
				"Client tool search may only return registered local tool names");
		ResponseToolSearchOutputItemParam.Builder output = ResponseToolSearchOutputItemParam.builder()
			.callId(callId)
			.execution(ResponseToolSearchOutputItemParam.Execution.CLIENT)
			.status(ResponseToolSearchOutputItemParam.Status.COMPLETED);
		for (String name : selected) {
			output.addTool(ResponsesRequestBuilder.functionTool(Objects.requireNonNull(definitions.get(name)),
					options.getStrict(), true));
		}
		return new UnknownPart(OpenAiResponsesMetadata.PROVIDER, "tool_search_output",
				ResponsesItemMapper.toJson(output.build()), null, Map.of());
	}

	@Override
	public Flux<ChatResponse> stream(Prompt prompt) {
		warnUnsupportedOptions(prompt.getOptions());
		Prompt requestPrompt = buildRequestPrompt(prompt);
		OpenAiResponsesChatOptions chatOptions = (OpenAiResponsesChatOptions) requestPrompt.getOptions();
		Assert.state(chatOptions != null, "Prompt options must be OpenAiResponsesChatOptions");
		if (chatOptions.getClientToolSearchHandler() != null) {
			return streamWithClientSearch(requestPrompt, List.of(), 0, UsageTotals.ZERO);
		}
		return streamRound(requestPrompt, response -> {
		});
	}

	private Flux<ChatResponse> streamWithClientSearch(Prompt prompt, List<MessagePart> previousParts, int round,
			UsageTotals previousUsage) {
		AtomicReference<ChatResponse> aggregatedRound = new AtomicReference<>();
		return streamRound(prompt, aggregatedRound::set).concatWith(Flux.defer(() -> {
			ChatResponse response = aggregatedRound.get();
			if (response == null) {
				return Flux.empty();
			}
			Generation roundResult = response.getResult();
			if (roundResult == null) {
				return Flux.empty();
			}
			List<ResponseToolSearchCall> searchCalls = roundResult.getOutput()
				.getParts()
				.stream()
				.filter(UnknownPart.class::isInstance)
				.map(UnknownPart.class::cast)
				.filter(part -> "tool_search_call".equals(part.kind()))
				.map(part -> {
					try {
						return ObjectMappers.jsonMapper().readValue(part.rawJson(), ResponseToolSearchCall.class);
					}
					catch (Exception ex) {
						throw new IllegalStateException("Could not read client tool search call", ex);
					}
				})
				.filter(call -> ResponseToolSearchCall.Execution.CLIENT.equals(call.execution()))
				.toList();
			if (searchCalls.isEmpty()) {
				if (previousParts.isEmpty()) {
					return Flux.empty();
				}
				ChatResponseMetadata metadata = withAccumulatedUsage(response.getMetadata(), previousUsage);
				return Flux.just(new ChatResponse(List.of(), metadata));
			}
			if (round == MAX_TOOL_SEARCH_ROUNDS) {
				return Flux.error(
						new IllegalStateException("Exceeded " + MAX_TOOL_SEARCH_ROUNDS + " client tool search rounds"));
			}
			OpenAiResponsesChatOptions options = (OpenAiResponsesChatOptions) prompt.getOptions();
			Assert.state(options != null, "Prompt options must be OpenAiResponsesChatOptions");
			return Mono.fromCallable(() -> {
				List<MessagePart> parts = new ArrayList<>(previousParts);
				parts.addAll(roundResult.getOutput().getParts());
				List<MessagePart> outputs = new ArrayList<>();
				for (ResponseToolSearchCall searchCall : searchCalls) {
					UnknownPart output = searchOutputPart(searchCall, options);
					parts.add(output);
					outputs.add(output);
				}
				List<Message> history = new ArrayList<>(prompt.getInstructions());
				// Replace the previous synthesized search transcript with the new one.
				if (!previousParts.isEmpty()) {
					history.remove(history.size() - 1);
				}
				history.add(AssistantMessage.builder().parts(parts).build());
				return new SearchContinuation(new Prompt(history, options), parts, outputs);
			}).subscribeOn(Schedulers.boundedElastic()).flatMapMany(continuation -> {
				ChatResponse outputChunk = new ChatResponse(
						List.of(new Generation(AssistantMessage.builder().parts(continuation.outputParts()).build())));
				UsageTotals accumulated = previousUsage.add(response.getMetadata().getUsage());
				return Flux.concat(Flux.just(outputChunk), streamWithClientSearch(continuation.prompt(),
						continuation.transcript(), round + 1, accumulated));
			});
		}));
	}

	private static ChatResponseMetadata withAccumulatedUsage(ChatResponseMetadata metadata, UsageTotals previousUsage) {
		Usage current = metadata.getUsage();
		UsageTotals total = previousUsage.add(current);
		Map<String, Object> values = metadata.entrySet()
			.stream()
			.collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
		return ChatResponseMetadata.builder()
			.metadata(values)
			.id(metadata.getId())
			.model(metadata.getModel())
			.rateLimit(metadata.getRateLimit())
			.promptMetadata(metadata.getPromptMetadata())
			.usage(new DefaultUsage(total.promptTokens(), total.completionTokens(),
					total.promptTokens() + total.completionTokens(), current.getNativeUsage(), total.cacheReadTokens(),
					total.cacheWriteTokens()))
			.build();
	}

	private Flux<ChatResponse> streamRound(Prompt requestPrompt, Consumer<ChatResponse> aggregatedResponseConsumer) {

		return Flux.deferContextual(contextView -> {
			ResponseCreateParams request = ResponsesRequestBuilder.build(requestPrompt, this.toolCallingManager);
			RequestOptions requestOptions = buildRequestOptions(requestPrompt);

			ChatModelObservationContext observationContext = ChatModelObservationContext.builder()
				.prompt(requestPrompt)
				.provider(AiProvider.OPENAI.value())
				.streaming(true)
				.build();
			Observation observation = ChatModelObservationDocumentation.CHAT_MODEL_OPERATION.observation(
					this.observationConvention, DEFAULT_OBSERVATION_CONVENTION, () -> observationContext,
					this.observationRegistry);
			Observation parentObservation = contextView.getOrDefault(ObservationThreadLocalAccessor.KEY, null);
			observation.parentObservation(parentObservation);
			// Briefly make the parent observation current while starting this one, so
			// Micrometer tracing derives the span's parent from the parent observation
			// rather than from whatever scope happens to be open on the current thread
			// (e.g. the servlet HTTP span).
			try (Observation.Scope ignored = parentObservation != null ? parentObservation.openScope()
					: Observation.Scope.NOOP) {
				observation.start();
			}

			Flux<ResponseStreamEvent> events = Flux.create(sink -> {
				AsyncStreamResponse<ResponseStreamEvent> response = this.openAiClientAsync.responses()
					.createStreaming(request, requestOptions);
				sink.onDispose(response::close);
				response.subscribe(sink::next).onCompleteFuture().whenComplete((unused, throwable) -> {
					if (throwable != null) {
						sink.error(throwable);
					}
					else {
						sink.complete();
					}
				});
			});

			// One assembler per subscription: it accumulates the transcript and the
			// running reasoning summary for this stream only.
			ResponsesStreamAssembler assembler = new ResponsesStreamAssembler();
			Flux<ChatResponse> chatResponses = events.concatMapIterable(assembler::apply);

			Flux<ChatResponse> observedResponses = chatResponses.doOnError(observation::error)
				.doFinally(signal -> observation.stop())
				.contextWrite(ctx -> ctx.put(ObservationThreadLocalAccessor.KEY, observation));

			return new MessageAggregator().aggregate(observedResponses, response -> {
				observationContext.setResponse(response);
				aggregatedResponseConsumer.accept(response);
			});
		});
	}

	/**
	 * Use the provided convention for reporting observation data.
	 * @param observationConvention the provided convention
	 */
	public void setObservationConvention(ChatModelObservationConvention observationConvention) {
		Assert.notNull(observationConvention, "observationConvention cannot be null");
		this.observationConvention = observationConvention;
	}

	private static boolean isFailed(Response response) {
		return response.status().filter(status -> ResponseStatus.FAILED.equals(status)).isPresent();
	}

	/**
	 * Warn once per option about portable settings the Responses API has no equivalent
	 * for. Only the incoming options are inspected: once merged into
	 * {@link OpenAiResponsesChatOptions} these read back as {@code null}, and that class
	 * warns from its own builder.
	 */
	private static void warnUnsupportedOptions(@Nullable ChatOptions chatOptions) {
		if (chatOptions == null || chatOptions instanceof OpenAiResponsesChatOptions) {
			return;
		}
		if (chatOptions.getTopK() != null) {
			OpenAiResponsesChatOptions.warnUnsupported("topK");
		}
		if (chatOptions.getStopSequences() != null && !chatOptions.getStopSequences().isEmpty()) {
			OpenAiResponsesChatOptions.warnUnsupported("stopSequences");
		}
		if (chatOptions.getFrequencyPenalty() != null) {
			OpenAiResponsesChatOptions.warnUnsupported("frequencyPenalty");
		}
		if (chatOptions.getPresencePenalty() != null) {
			OpenAiResponsesChatOptions.warnUnsupported("presencePenalty");
		}
	}

	/**
	 * Resolve the options the request is built from.
	 * <p>
	 * A prompt without options gets this model's defaults, and portable
	 * {@link ChatOptions} are merged over them, so a {@code ChatClient} request that only
	 * sets a temperature keeps the configured model, reasoning effort and hosted tools.
	 * <p>
	 * Runtime options that are already {@link OpenAiResponsesChatOptions}
	 * <em>replace</em> the defaults rather than merging with them: they are a complete
	 * specification of the request, so a setting they leave unset falls back to
	 * {@link OpenAiResponsesChatOptions}' own default and not to this model's. This is
	 * what {@code OpenAiChatModel} does with native options too, and it is why
	 * {@link OpenAiResponsesChatOptions#mutate()} exists - start from the model's options
	 * to override one field and keep the rest.
	 */
	private Prompt buildRequestPrompt(Prompt prompt) {
		ChatOptions runtimeOptions = prompt.getOptions();
		if (runtimeOptions == null) {
			return prompt.mutate().chatOptions(this.options).build();
		}
		if (runtimeOptions instanceof OpenAiResponsesChatOptions) {
			return prompt;
		}
		OpenAiResponsesChatOptions.Builder builder = this.options.mutate();
		builder.combineWith(runtimeOptions.mutate());
		return prompt.mutate().chatOptions(builder.build()).build();
	}

	private RequestOptions buildRequestOptions(Prompt prompt) {
		OpenAiResponsesChatOptions chatOptions = (OpenAiResponsesChatOptions) prompt.getOptions();
		Assert.state(chatOptions != null, "Prompt options must be OpenAiResponsesChatOptions type");
		RequestOptions.Builder requestOptions = RequestOptions.builder();
		if (chatOptions.getTimeout() != null) {
			requestOptions.timeout(chatOptions.getTimeout());
		}
		return requestOptions.build();
	}

	private record UsageTotals(int promptTokens, int completionTokens, long cacheReadTokens, long cacheWriteTokens) {

		private static final UsageTotals ZERO = new UsageTotals(0, 0, 0, 0);

		UsageTotals add(Usage usage) {
			return new UsageTotals(this.promptTokens + usage.getPromptTokens(),
					this.completionTokens + usage.getCompletionTokens(),
					this.cacheReadTokens + Objects.requireNonNullElse(usage.getCacheReadInputTokens(), 0L),
					this.cacheWriteTokens + Objects.requireNonNullElse(usage.getCacheWriteInputTokens(), 0L));
		}

	}

	private record SearchContinuation(Prompt prompt, List<MessagePart> transcript, List<MessagePart> outputParts) {
	}

	/**
	 * Builder for {@link OpenAiResponsesChatModel} instances. Mirrors
	 * {@code OpenAiChatModel.Builder}, so the two models are configured the same way.
	 */
	public static final class Builder {

		private @Nullable OpenAIClient openAiClient;

		private @Nullable OpenAIClientAsync openAiClientAsync;

		private @Nullable OpenAiResponsesChatOptions options;

		private @Nullable ToolCallingManager toolCallingManager;

		private @Nullable ObservationRegistry observationRegistry;

		private @Nullable MeterRegistry meterRegistry;

		private List<OpenAiHttpClientBuilderCustomizer> httpClientCustomizers = new ArrayList<>();

		private Builder() {
		}

		public Builder openAiClient(OpenAIClient openAiClient) {
			this.openAiClient = openAiClient;
			return this;
		}

		public Builder openAiClientAsync(OpenAIClientAsync openAiClientAsync) {
			this.openAiClientAsync = openAiClientAsync;
			return this;
		}

		public Builder options(OpenAiResponsesChatOptions options) {
			this.options = options;
			return this;
		}

		/**
		 * Sets the tool calling manager used to resolve tool definitions. This model
		 * never executes tools: {@code ToolCallingAdvisor} does.
		 */
		public Builder toolCallingManager(ToolCallingManager toolCallingManager) {
			this.toolCallingManager = toolCallingManager;
			return this;
		}

		public Builder observationRegistry(ObservationRegistry observationRegistry) {
			this.observationRegistry = observationRegistry;
			return this;
		}

		public Builder meterRegistry(@Nullable MeterRegistry meterRegistry) {
			this.meterRegistry = meterRegistry;
			return this;
		}

		/**
		 * Registers an {@link OpenAiHttpClientBuilderCustomizer} that mutates the
		 * underlying OkHttp client builder before the OpenAI clients are constructed.
		 * Customizers are applied in registration order, after Spring AI's own defaults,
		 * so user code wins.
		 */
		public Builder httpClientBuilderCustomizer(OpenAiHttpClientBuilderCustomizer customizer) {
			Assert.notNull(customizer, "customizer cannot be null");
			this.httpClientCustomizers.add(customizer);
			return this;
		}

		/**
		 * Sets the full list of customizers to apply, replacing any registered earlier on
		 * this builder. The order of the list is preserved.
		 */
		public Builder httpClientBuilderCustomizers(List<OpenAiHttpClientBuilderCustomizer> customizers) {
			Assert.notNull(customizers, "customizers cannot be null");
			this.httpClientCustomizers = new ArrayList<>(customizers);
			return this;
		}

		public OpenAiResponsesChatModel build() {
			OpenAiResponsesChatOptions resolvedOptions = Objects.requireNonNullElseGet(this.options,
					() -> OpenAiResponsesChatOptions.builder().build());
			ObservationRegistry resolvedObservationRegistry = Objects.requireNonNullElse(this.observationRegistry,
					ObservationRegistry.NOOP);
			if (OpenAiSetup.detectModelProvider(resolvedOptions.isMicrosoftFoundry(), false,
					resolvedOptions.getBaseUrl(), resolvedOptions.getMicrosoftDeploymentName(),
					resolvedOptions.getMicrosoftFoundryServiceVersion()) == OpenAiSetup.ModelProvider.GITHUB_MODELS) {
				throw new IllegalStateException("GitHub Models does not support the OpenAI Responses API");
			}

			OpenAIClient resolvedClient = Objects.requireNonNullElseGet(this.openAiClient,
					() -> OpenAiSetup.setupSyncClient(resolvedOptions.getBaseUrl(), resolvedOptions.getApiKey(),
							resolvedOptions.getCredential(), resolvedOptions.getMicrosoftDeploymentName(),
							resolvedOptions.getMicrosoftFoundryServiceVersion(), resolvedOptions.getOrganizationId(),
							resolvedOptions.isMicrosoftFoundry(), false, resolvedOptions.getModel(),
							Objects.requireNonNullElse(resolvedOptions.getTimeout(),
									AbstractOpenAiOptions.DEFAULT_TIMEOUT),
							resolvedOptions.getMaxRetries(), resolvedOptions.getProxy(),
							resolvedOptions.getCustomHeaders(), resolvedObservationRegistry, this.meterRegistry,
							this.httpClientCustomizers));

			OpenAIClientAsync resolvedClientAsync = Objects.requireNonNullElseGet(this.openAiClientAsync,
					() -> OpenAiSetup.setupAsyncClient(resolvedOptions.getBaseUrl(), resolvedOptions.getApiKey(),
							resolvedOptions.getCredential(), resolvedOptions.getMicrosoftDeploymentName(),
							resolvedOptions.getMicrosoftFoundryServiceVersion(), resolvedOptions.getOrganizationId(),
							resolvedOptions.isMicrosoftFoundry(), false, resolvedOptions.getModel(),
							Objects.requireNonNullElse(resolvedOptions.getTimeout(),
									AbstractOpenAiOptions.DEFAULT_TIMEOUT),
							resolvedOptions.getMaxRetries(), resolvedOptions.getProxy(),
							resolvedOptions.getCustomHeaders(), resolvedObservationRegistry, this.meterRegistry,
							this.httpClientCustomizers));

			ToolCallingManager resolvedToolCallingManager = Objects.requireNonNullElse(this.toolCallingManager,
					ToolCallingManager.builder().observationRegistry(resolvedObservationRegistry).build());

			return new OpenAiResponsesChatModel(resolvedClient, resolvedClientAsync, resolvedOptions,
					resolvedObservationRegistry, resolvedToolCallingManager);
		}

	}

}
