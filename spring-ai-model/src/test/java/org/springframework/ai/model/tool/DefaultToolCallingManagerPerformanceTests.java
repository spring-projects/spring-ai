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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.DefaultToolDefinition;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.tool.resolution.StaticToolCallbackResolver;

import static org.assertj.core.api.Assertions.assertThat;

class DefaultToolCallingManagerPerformanceTests {

	private static final int TOOL_COUNT = 4;

	private static final int WARMUP_ROUNDS = 3;

	private static final int MEASUREMENT_ROUNDS = 10;

	private static final long CALLBACK_DELAY_MILLIS = 25;

	@Test
	void writeSequentialVersusConcurrentLatencyReport() throws IOException {
		List<ToolCallback> callbacks = new ArrayList<>();
		List<AssistantMessage.ToolCall> calls = new ArrayList<>();
		for (int i = 0; i < TOOL_COUNT; i++) {
			String name = "delay-" + i;
			callbacks.add(new DelayedCallback(name));
			calls.add(new AssistantMessage.ToolCall("call-" + i, "function", name, "{}"));
		}

		Prompt prompt = new Prompt(new UserMessage("performance test"),
				ToolCallingChatOptions.builder().toolCallbacks(callbacks).build());
		ChatResponse response = ChatResponse.builder()
			.generations(List.of(new Generation(
					AssistantMessage.builder().content("").properties(Map.of()).toolCalls(calls).build())))
			.build();
		ToolCallingManager sequentialManager = manager(callbacks, 1, null);
		ExecutorService executor = Executors.newFixedThreadPool(TOOL_COUNT);
		ToolCallingManager concurrentManager = manager(callbacks, TOOL_COUNT, executor);
		List<Long> sequentialSamples = new ArrayList<>();
		List<Long> concurrentSamples = new ArrayList<>();

		try {
			for (int i = 0; i < WARMUP_ROUNDS; i++) {
				runBatch(sequentialManager, prompt, response);
				runBatch(concurrentManager, prompt, response);
			}
			for (int i = 0; i < MEASUREMENT_ROUNDS; i++) {
				sequentialSamples.add(runBatch(sequentialManager, prompt, response));
				concurrentSamples.add(runBatch(concurrentManager, prompt, response));
			}
		}
		finally {
			executor.shutdownNow();
		}

		Path report = Path.of("target", "performance-results.csv");
		Files.createDirectories(report.getParent());
		List<String> rows = new ArrayList<>();
		rows.add("strategy,sample,tool_count,callback_delay_ms,elapsed_ms");
		appendSamples(rows, "sequential", sequentialSamples);
		appendSamples(rows, "concurrent", concurrentSamples);
		Files.write(report, rows);

		double sequentialMedian = percentileMillis(sequentialSamples, 0.50);
		double concurrentMedian = percentileMillis(concurrentSamples, 0.50);
		double speedup = sequentialMedian / concurrentMedian;
		System.out.printf(
				"PERFORMANCE_SUMMARY sequential_median_ms=%.3f concurrent_median_ms=%.3f "
						+ "median_speedup=%.2fx sequential_p95_ms=%.3f concurrent_p95_ms=%.3f report=%s%n",
				sequentialMedian, concurrentMedian, speedup, percentileMillis(sequentialSamples, 0.95),
				percentileMillis(concurrentSamples, 0.95), report);
	}

	private static ToolCallingManager manager(List<ToolCallback> callbacks, int maxConcurrentToolCalls,
			ExecutorService executor) {
		DefaultToolCallingManager.Builder builder = DefaultToolCallingManager.builder()
			.toolCallbackResolver(new StaticToolCallbackResolver(callbacks))
			.maxConcurrentToolCalls(maxConcurrentToolCalls);
		if (executor != null) {
			builder.toolCallExecutor(executor);
		}
		return builder.build();
	}

	private static long runBatch(ToolCallingManager manager, Prompt prompt, ChatResponse response) {
		long startedAt = System.nanoTime();
		var result = manager.executeToolCalls(prompt, response);
		long elapsedNanos = System.nanoTime() - startedAt;
		ToolResponseMessage toolResponses = result.conversationHistory()
			.stream()
			.filter(ToolResponseMessage.class::isInstance)
			.map(ToolResponseMessage.class::cast)
			.findFirst()
			.orElseThrow();
		assertThat(toolResponses.getResponses()).hasSize(TOOL_COUNT);
		return elapsedNanos;
	}

	private static void appendSamples(List<String> rows, String strategy, List<Long> samples) {
		for (int i = 0; i < samples.size(); i++) {
			double elapsedMillis = samples.get(i) / 1_000_000.0;
			rows.add(String.format("%s,%d,%d,%d,%.3f", strategy, i + 1, TOOL_COUNT, CALLBACK_DELAY_MILLIS,
					elapsedMillis));
		}
	}

	private static double percentileMillis(List<Long> samples, double percentile) {
		List<Long> sortedSamples = samples.stream().sorted().toList();
		int index = (int) Math.ceil(percentile * sortedSamples.size()) - 1;
		return sortedSamples.get(index) / 1_000_000.0;
	}

	static class DelayedCallback implements ToolCallback {

		private final ToolDefinition definition;

		DelayedCallback(String name) {
			this.definition = DefaultToolDefinition.builder().name(name).inputSchema("{}").build();
		}

		@Override
		public ToolDefinition getToolDefinition() {
			return this.definition;
		}

		@Override
		public String call(String input) {
			try {
				TimeUnit.MILLISECONDS.sleep(CALLBACK_DELAY_MILLIS);
			}
			catch (InterruptedException ex) {
				Thread.currentThread().interrupt();
				throw new IllegalStateException("Performance callback interrupted", ex);
			}
			return "ok";
		}

	}

}
