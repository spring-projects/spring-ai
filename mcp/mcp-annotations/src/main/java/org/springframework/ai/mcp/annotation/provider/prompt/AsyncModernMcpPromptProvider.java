/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.annotation.provider.prompt;

import java.lang.reflect.Method;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.modern.server.McpAsyncNotifier;
import io.modelcontextprotocol.modern.server.feature.McpAsyncPrompt;
import io.modelcontextprotocol.util.Assert;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.jspecify.annotations.Nullable;

import org.springframework.ai.mcp.annotation.McpPrompt;
import org.springframework.ai.mcp.annotation.adapter.PromptAdapter;
import org.springframework.ai.mcp.annotation.common.ModernMethodSupport;
import org.springframework.ai.mcp.annotation.method.prompt.AsyncModernMcpPromptMethodCallback;
import org.springframework.ai.mcp.modern.McpSchemaConverter;

/**
 * The asynchronous twin of {@link SyncModernMcpPromptProvider}: creates
 * {@link McpAsyncPrompt}s for a 2026-07-28 ("modern") MCP server from methods annotated
 * with {@link McpPrompt}. Each method is served by an
 * {@link AsyncModernMcpPromptMethodCallback} and requires the client capabilities listed
 * in {@link McpPrompt#requiredCapabilities()}.
 *
 * @author Christian Tzolov
 * @since 2.1.0
 */
public class AsyncModernMcpPromptProvider {

	private static final Log logger = LogFactory.getLog(AsyncModernMcpPromptProvider.class);

	private final List<Object> promptObjects;

	private @Nullable McpJsonMapper jsonMapper;

	public AsyncModernMcpPromptProvider(List<Object> promptObjects) {
		Assert.notNull(promptObjects, "promptObjects cannot be null");
		this.promptObjects = promptObjects;
	}

	/**
	 * Sets the mapper the prompt methods convert their MRTR input responses with,
	 * normally the server's. Unset, the SDK default is used.
	 */
	public void setJsonMapper(@Nullable McpJsonMapper jsonMapper) {
		this.jsonMapper = jsonMapper;
	}

	public List<McpAsyncPrompt> getPrompts() {
		List<McpAsyncPrompt> prompts = this.promptObjects.stream()
			.flatMap(bean -> Stream.of(this.doGetClassMethods(bean))
				.filter(method -> method.isAnnotationPresent(McpPrompt.class))
				.filter(ModernMethodSupport.filterLegacyContextMethods(McpAsyncNotifier.class))
				.sorted(Comparator.comparing(Method::getName))
				.map(method -> {
					McpPrompt annotation = method.getAnnotation(McpPrompt.class);
					var prompt = PromptAdapter.asPrompt(annotation, method);
					AsyncModernMcpPromptMethodCallback callback = AsyncModernMcpPromptMethodCallback.builder()
						.method(method)
						.bean(bean)
						.prompt(prompt)
						.jsonMapper(this.jsonMapper)
						.build();
					return McpAsyncPrompt.of(McpSchemaConverter.toModern(prompt),
							ModernMethodSupport.requiredCapabilities(method, annotation.requiredCapabilities()),
							callback);
				}))
			.toList();
		if (prompts.isEmpty() && logger.isWarnEnabled()) {
			logger.warn("No prompt methods found in the provided prompt objects: " + this.promptObjects);
		}
		return prompts;
	}

	protected Method[] doGetClassMethods(Object bean) {
		return bean.getClass().getDeclaredMethods();
	}

}
