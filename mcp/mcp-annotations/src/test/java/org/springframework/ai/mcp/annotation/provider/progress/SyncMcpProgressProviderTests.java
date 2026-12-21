/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.annotation.provider.progress;

import java.util.List;
import java.util.function.Consumer;

import io.modelcontextprotocol.spec.McpSchema.ProgressNotification;
import org.junit.jupiter.api.Test;

import org.springframework.ai.mcp.annotation.McpProgress;
import org.springframework.ai.mcp.annotation.method.progress.SyncProgressSpecification;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@link SyncMcpProgressProvider}.
 *
 * @author Christian Tzolov
 */
public class SyncMcpProgressProviderTests {

	@Test
	void testGetProgressSpecifications() {
		ProgressHandler progressHandler = new ProgressHandler();
		SyncMcpProgressProvider provider = new SyncMcpProgressProvider(List.of(progressHandler));

		List<SyncProgressSpecification> specifications = provider.getProgressSpecifications();
		List<Consumer<ProgressNotification>> consumers = specifications.stream()
			.map(SyncProgressSpecification::progressHandler)
			.toList();

		// Should find 3 valid annotated methods (invalid return type method is filtered
		// out)
		assertThat(consumers).hasSize(3);

		// Test all consumers and verify at least one sets each expected field
		ProgressNotification notification = ProgressNotification.builder("test-token-123", 0.5)
			.total(100.0)
			.message("Test progress message")
			.build();

		// Call all consumers
		for (Consumer<ProgressNotification> consumer : consumers) {
			consumer.accept(notification);
		}

		// Verify that at least one method set the notification
		assertThat(progressHandler.lastNotification).isEqualTo(notification);

		// Verify that at least one method set the individual parameters
		assertThat(progressHandler.lastProgress).isEqualTo(notification.progress());
		assertThat(progressHandler.lastProgressToken).isEqualTo(notification.progressToken());
		assertThat(progressHandler.lastTotal).isEqualTo(String.valueOf(notification.total()));
	}

	@Test
	void testEmptyList() {
		SyncMcpProgressProvider provider = new SyncMcpProgressProvider(List.of());

		List<Consumer<ProgressNotification>> consumers = provider.getProgressSpecifications()
			.stream()
			.map(SyncProgressSpecification::progressHandler)
			.toList();

		assertThat(consumers).isEmpty();
	}

	@Test
	void testMultipleObjects() {
		ProgressHandler handler1 = new ProgressHandler();
		ProgressHandler handler2 = new ProgressHandler();
		SyncMcpProgressProvider provider = new SyncMcpProgressProvider(List.of(handler1, handler2));

		List<Consumer<ProgressNotification>> consumers = provider.getProgressSpecifications()
			.stream()
			.map(SyncProgressSpecification::progressHandler)
			.toList();

		// Should find 6 valid annotated methods (3 from each handler)
		assertThat(consumers).hasSize(6);
	}

	@Test
	void testNullProgressObjects() {
		SyncMcpProgressProvider provider = new SyncMcpProgressProvider(null);

		List<Consumer<ProgressNotification>> consumers = provider.getProgressSpecifications()
			.stream()
			.map(SyncProgressSpecification::progressHandler)
			.toList();

		assertThat(consumers).isEmpty();
	}

	@Test
	void testClientIdExtraction() {
		ProgressHandler handler = new ProgressHandler();
		SyncMcpProgressProvider provider = new SyncMcpProgressProvider(List.of(handler));

		List<SyncProgressSpecification> specifications = provider.getProgressSpecifications();

		// All specifications should have at least one non-empty client Id
		assertThat(specifications).allMatch(spec -> spec.clients().length > 0);
	}

	/**
	 * Test class with progress handler methods.
	 */
	static class ProgressHandler {

		private ProgressNotification lastNotification;

		private Double lastProgress;

		private String lastProgressToken;

		private String lastTotal;

		@McpProgress(clients = "my-client-id")
		public void handleProgressNotification(ProgressNotification notification) {
			this.lastNotification = notification;
		}

		@McpProgress(clients = "my-client-id")
		public void handleProgressWithParams(Double progress, String progressToken, String total) {
			this.lastProgress = progress;
			this.lastProgressToken = progressToken;
			this.lastTotal = total;
		}

		@McpProgress(clients = "my-client-id")
		public void handleProgressWithPrimitiveDouble(double progress, String progressToken, String total) {
			this.lastProgress = progress;
			this.lastProgressToken = progressToken;
			this.lastTotal = total;
		}

		// This method is not annotated and should be ignored
		public void notAnnotatedMethod(ProgressNotification notification) {
			// This method should be ignored
		}

		// This method has invalid return type and should be ignored
		@McpProgress(clients = "my-client-id")
		public String invalidReturnType(ProgressNotification notification) {
			return "Invalid";
		}

	}

}
