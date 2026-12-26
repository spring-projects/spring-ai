/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.annotation.provider.complete;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;

import io.modelcontextprotocol.modern.server.feature.McpSyncCompletionHandler;
import io.modelcontextprotocol.util.Assert;

import org.springframework.ai.mcp.annotation.McpComplete;
import org.springframework.ai.mcp.annotation.common.ModernMethodSupport;
import org.springframework.ai.mcp.annotation.method.complete.SyncModernMcpCompleteMethodCallback;

/**
 * Creates the completion handlers of a 2026-07-28 ("modern") MCP server from methods
 * annotated with {@link McpComplete}. Each method is served by a
 * {@link SyncModernMcpCompleteMethodCallback}.
 * <p>
 * A handler completes every argument of the prompt or resource template that its
 * annotation names, and answers only once it is attached to that prompt or template with
 * {@code McpSyncPrompt.withCompletionHandler} or
 * {@code SyncResourceTemplateRegistration.withCompletionHandler}. The Spring entry points
 * attach them to the annotated prompts and templates.
 *
 * @author Christian Tzolov
 * @since 2.1.0
 */
public class SyncModernMcpCompleteProvider {

	private final List<Object> completeObjects;

	public SyncModernMcpCompleteProvider(List<Object> completeObjects) {
		Assert.notNull(completeObjects, "completeObjects cannot be null");
		this.completeObjects = completeObjects;
	}

	/**
	 * The handlers of the {@code @McpComplete(prompt = ...)} methods, keyed by prompt
	 * name.
	 * @throws IllegalArgumentException if two methods complete the same prompt
	 */
	public Map<String, McpSyncCompletionHandler> getPromptCompletions() {
		return completions(true);
	}

	/**
	 * The handlers of the {@code @McpComplete(uri = ...)} methods, keyed by URI template.
	 * @throws IllegalArgumentException if two methods complete the same URI template
	 */
	public Map<String, McpSyncCompletionHandler> getResourceCompletions() {
		return completions(false);
	}

	private Map<String, McpSyncCompletionHandler> completions(boolean prompts) {
		return ModernCompleteMethods.collect(this.completeObjects, this::doGetClassMethods,
				ModernMethodSupport.filterAsyncReturnTypeMethods()
					.and(ModernMethodSupport.filterLegacyContextMethods()),
				prompts,
				(bean, method) -> SyncModernMcpCompleteMethodCallback.builder()
					.method(method)
					.bean(bean)
					.complete(method.getAnnotation(McpComplete.class))
					.build());
	}

	protected Method[] doGetClassMethods(Object bean) {
		return bean.getClass().getDeclaredMethods();
	}

}
