/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.client.advisor;

import reactor.core.scheduler.Scheduler;

import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.model.tool.ToolExecutionEligibilityChecker;

/**
 * @author Christian Tzolov
 * @deprecated since 2.0.0 in favor of {@link ToolCallingAdvisor}. This is kept for
 * backward compatibility and will be removed in a future release.
 */
@Deprecated(since = "2.0.0", forRemoval = true)
public class ToolCallAdvisor extends ToolCallingAdvisor {

	protected ToolCallAdvisor(ToolCallingManager toolCallingManager,
			ToolExecutionEligibilityChecker toolExecutionEligibilityChecker, int advisorOrder,
			boolean conversationHistoryEnabled) {
		super(toolCallingManager, toolExecutionEligibilityChecker, advisorOrder, conversationHistoryEnabled);
	}

	protected ToolCallAdvisor(ToolCallingManager toolCallingManager,
			ToolExecutionEligibilityChecker toolExecutionEligibilityChecker, int advisorOrder,
			boolean conversationHistoryEnabled, Scheduler toolExecutionScheduler) {
		super(toolCallingManager, toolExecutionEligibilityChecker, advisorOrder, conversationHistoryEnabled,
				toolExecutionScheduler);
	}

	/**
	 * @deprecated since 2.0.0 in favor of {@link ToolCallingAdvisor#builder()}.
	 */
	@Deprecated(since = "2.0.0", forRemoval = true)
	public static Builder<?> builder() {
		return new Builder<>();
	}

	/**
	 * @deprecated since 2.0.0 in favor of {@link ToolCallingAdvisor.Builder}.
	 */
	@Deprecated(since = "2.0.0", forRemoval = true)
	public static class Builder<T extends Builder<T>> extends ToolCallingAdvisor.Builder<T> {

		@Deprecated(since = "2.0.0", forRemoval = true)
		protected Builder() {
		}

		@Deprecated(since = "2.0.0", forRemoval = true)
		@Override
		public ToolCallAdvisor build() {
			return new ToolCallAdvisor(getToolCallingManager(), getToolExecutionEligibilityChecker(), getAdvisorOrder(),
					isConversationHistoryEnabled(), getToolExecutionScheduler());
		}

	}

}
