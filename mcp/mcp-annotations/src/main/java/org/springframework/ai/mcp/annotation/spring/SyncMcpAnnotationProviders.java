/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.annotation.spring;

import java.lang.reflect.Method;
import java.util.List;

import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.modern.server.feature.McpSyncPrompt;
import io.modelcontextprotocol.modern.server.feature.McpSyncTool;
import io.modelcontextprotocol.server.McpServerFeatures.SyncCompletionSpecification;
import io.modelcontextprotocol.server.McpServerFeatures.SyncPromptSpecification;
import io.modelcontextprotocol.server.McpServerFeatures.SyncResourceSpecification;
import io.modelcontextprotocol.server.McpServerFeatures.SyncResourceTemplateSpecification;
import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.server.McpStatelessServerFeatures;
import org.jspecify.annotations.Nullable;

import org.springframework.ai.mcp.annotation.method.changed.prompt.SyncPromptListChangedSpecification;
import org.springframework.ai.mcp.annotation.method.changed.resource.SyncResourceListChangedSpecification;
import org.springframework.ai.mcp.annotation.method.changed.tool.SyncToolListChangedSpecification;
import org.springframework.ai.mcp.annotation.method.elicitation.SyncElicitationSpecification;
import org.springframework.ai.mcp.annotation.method.logging.SyncLoggingSpecification;
import org.springframework.ai.mcp.annotation.method.progress.SyncProgressSpecification;
import org.springframework.ai.mcp.annotation.method.sampling.SyncSamplingSpecification;
import org.springframework.ai.mcp.annotation.provider.changed.prompt.SyncMcpPromptListChangedProvider;
import org.springframework.ai.mcp.annotation.provider.changed.resource.SyncMcpResourceListChangedProvider;
import org.springframework.ai.mcp.annotation.provider.changed.tool.SyncMcpToolListChangedProvider;
import org.springframework.ai.mcp.annotation.provider.complete.SyncMcpCompleteProvider;
import org.springframework.ai.mcp.annotation.provider.complete.SyncModernMcpCompleteProvider;
import org.springframework.ai.mcp.annotation.provider.complete.SyncStatelessMcpCompleteProvider;
import org.springframework.ai.mcp.annotation.provider.elicitation.SyncMcpElicitationProvider;
import org.springframework.ai.mcp.annotation.provider.logging.SyncMcpLoggingProvider;
import org.springframework.ai.mcp.annotation.provider.progress.SyncMcpProgressProvider;
import org.springframework.ai.mcp.annotation.provider.prompt.SyncMcpPromptProvider;
import org.springframework.ai.mcp.annotation.provider.prompt.SyncModernMcpPromptProvider;
import org.springframework.ai.mcp.annotation.provider.prompt.SyncStatelessMcpPromptProvider;
import org.springframework.ai.mcp.annotation.provider.resource.SyncMcpResourceProvider;
import org.springframework.ai.mcp.annotation.provider.resource.SyncModernMcpResourceProvider;
import org.springframework.ai.mcp.annotation.provider.resource.SyncStatelessMcpResourceProvider;
import org.springframework.ai.mcp.annotation.provider.sampling.SyncMcpSamplingProvider;
import org.springframework.ai.mcp.annotation.provider.tool.SyncMcpToolProvider;
import org.springframework.ai.mcp.annotation.provider.tool.SyncModernMcpToolProvider;
import org.springframework.ai.mcp.annotation.provider.tool.SyncStatelessMcpToolProvider;
import org.springframework.ai.mcp.modern.SyncResourceRegistration;
import org.springframework.ai.mcp.modern.SyncResourceTemplateRegistration;

/**
 * @author Christian Tzolov
 */
public final class SyncMcpAnnotationProviders {

	private SyncMcpAnnotationProviders() {
	}

	//
	// UTILITIES
	//

	// TOOLS
	public static List<SyncToolSpecification> toolSpecifications(List<Object> toolObjects) {
		return toolSpecifications(toolObjects, null);
	}

	/**
	 * @param jsonMapper the server mapper for tool arguments and results, or null for the
	 * default
	 * @since 2.1.2
	 */
	public static List<SyncToolSpecification> toolSpecifications(List<Object> toolObjects,
			@Nullable McpJsonMapper jsonMapper) {
		SpringAiSyncToolProvider provider = new SpringAiSyncToolProvider(toolObjects);
		if (jsonMapper != null) {
			provider.setJsonMapper(jsonMapper);
		}
		return provider.getToolSpecifications();
	}

	public static List<McpStatelessServerFeatures.SyncToolSpecification> statelessToolSpecifications(
			List<Object> toolObjects) {
		return statelessToolSpecifications(toolObjects, null);
	}

	/**
	 * @param jsonMapper the server mapper for tool arguments and results, or null for the
	 * default
	 * @since 2.1.2
	 */
	public static List<McpStatelessServerFeatures.SyncToolSpecification> statelessToolSpecifications(
			List<Object> toolObjects, @Nullable McpJsonMapper jsonMapper) {
		SpringAiSyncStatelessToolProvider provider = new SpringAiSyncStatelessToolProvider(toolObjects);
		if (jsonMapper != null) {
			provider.setJsonMapper(jsonMapper);
		}
		return provider.getToolSpecifications();
	}

	// COMPLETE
	public static List<SyncCompletionSpecification> completeSpecifications(List<Object> completeObjects) {
		return new SpringAiSyncMcpCompleteProvider(completeObjects).getCompleteSpecifications();
	}

	public static List<McpStatelessServerFeatures.SyncCompletionSpecification> statelessCompleteSpecifications(
			List<Object> completeObjects) {
		return new SpringAiSyncStatelessMcpCompleteProvider(completeObjects).getCompleteSpecifications();
	}

	// PROMPT
	public static List<SyncPromptSpecification> promptSpecifications(List<Object> promptObjects) {
		return new SpringAiSyncMcpPromptProvider(promptObjects).getPromptSpecifications();
	}

	public static List<McpStatelessServerFeatures.SyncPromptSpecification> statelessPromptSpecifications(
			List<Object> promptObjects) {
		return new SpringAiSyncStatelessPromptProvider(promptObjects).getPromptSpecifications();
	}

	// RESOURCE
	public static List<SyncResourceSpecification> resourceSpecifications(List<Object> resourceObjects) {
		return new SpringAiSyncMcpResourceProvider(resourceObjects).getResourceSpecifications();
	}

	public static List<McpStatelessServerFeatures.SyncResourceSpecification> statelessResourceSpecifications(
			List<Object> resourceObjects) {
		return new SpringAiSyncStatelessResourceProvider(resourceObjects).getResourceSpecifications();
	}

	// RESOURCE TEMPLATE
	public static List<SyncResourceTemplateSpecification> resourceTemplateSpecifications(List<Object> resourceObjects) {
		return new SpringAiSyncMcpResourceProvider(resourceObjects).getResourceTemplateSpecifications();
	}

	public static List<McpStatelessServerFeatures.SyncResourceTemplateSpecification> statelessResourceTemplateSpecifications(
			List<Object> resourceObjects) {
		return new SpringAiSyncStatelessResourceProvider(resourceObjects).getResourceTemplateSpecifications();
	}

	// MODERN (2026-07-28) SERVER
	/**
	 * @since 2.1.0
	 */
	public static List<McpSyncTool> modernTools(List<Object> toolObjects) {
		return modernTools(toolObjects, null);
	}

	/**
	 * @param jsonMapper the server mapper for tool schemas, arguments, results and MRTR
	 * input responses, or {@code null} to use the defaults
	 * @since 2.1.0
	 */
	public static List<McpSyncTool> modernTools(List<Object> toolObjects, @Nullable McpJsonMapper jsonMapper) {
		SpringAiSyncModernToolProvider provider = new SpringAiSyncModernToolProvider(toolObjects);
		if (jsonMapper != null) {
			provider.setJsonMapper(jsonMapper);
		}
		return provider.getTools();
	}

	/**
	 * @since 2.1.0
	 */
	public static List<McpSyncPrompt> modernPrompts(List<Object> promptObjects) {
		return modernPrompts(promptObjects, null);
	}

	/**
	 * @param jsonMapper the server's mapper, used for converting MRTR input responses, or
	 * {@code null} for the SDK default
	 * @since 2.1.0
	 */
	public static List<McpSyncPrompt> modernPrompts(List<Object> promptObjects, @Nullable McpJsonMapper jsonMapper) {
		SpringAiSyncModernPromptProvider provider = new SpringAiSyncModernPromptProvider(promptObjects);
		provider.setJsonMapper(jsonMapper);
		return provider.getPrompts();
	}

	/**
	 * The prompts of the {@code @McpPrompt} methods, each with the completion handler of
	 * the {@code @McpComplete(prompt = ...)} method that names it.
	 * @param completeObjects the beans with {@code @McpComplete} methods
	 * @param jsonMapper the server's mapper, used for converting MRTR input responses, or
	 * {@code null} for the SDK default
	 * @throws IllegalStateException if a {@code @McpComplete} method names a prompt that
	 * no {@code @McpPrompt} method defines
	 * @since 2.1.0
	 */
	public static List<McpSyncPrompt> modernPrompts(List<Object> promptObjects, List<Object> completeObjects,
			@Nullable McpJsonMapper jsonMapper) {
		return ModernCompletionJoin.prompts(modernPrompts(promptObjects, jsonMapper),
				new SpringAiSyncModernCompleteProvider(completeObjects).getPromptCompletions(),
				prompt -> prompt.definition().name(), McpSyncPrompt::withCompletionHandler, promptObjects,
				ModernCompletionJoin.SYNC_PROMPTS);
	}

	/**
	 * @since 2.1.0
	 */
	public static List<SyncResourceRegistration> modernResources(List<Object> resourceObjects) {
		return modernResources(resourceObjects, null);
	}

	/**
	 * @param jsonMapper the server's mapper, used for converting MRTR input responses, or
	 * {@code null} for the SDK default
	 * @since 2.1.0
	 */
	public static List<SyncResourceRegistration> modernResources(List<Object> resourceObjects,
			@Nullable McpJsonMapper jsonMapper) {
		SpringAiSyncModernResourceProvider provider = new SpringAiSyncModernResourceProvider(resourceObjects);
		provider.setJsonMapper(jsonMapper);
		return provider.getResources();
	}

	/**
	 * @since 2.1.0
	 */
	public static List<SyncResourceTemplateRegistration> modernResourceTemplates(List<Object> resourceObjects) {
		return modernResourceTemplates(resourceObjects, null);
	}

	/**
	 * @param jsonMapper the server's mapper, used for converting MRTR input responses, or
	 * {@code null} for the SDK default
	 * @since 2.1.0
	 */
	public static List<SyncResourceTemplateRegistration> modernResourceTemplates(List<Object> resourceObjects,
			@Nullable McpJsonMapper jsonMapper) {
		SpringAiSyncModernResourceProvider provider = new SpringAiSyncModernResourceProvider(resourceObjects);
		provider.setJsonMapper(jsonMapper);
		return provider.getResourceTemplates();
	}

	/**
	 * The resource templates of the {@code @McpResource} methods, each with the
	 * completion handler of the {@code @McpComplete(uri = ...)} method that names its URI
	 * template.
	 * @param completeObjects the beans with {@code @McpComplete} methods
	 * @param jsonMapper the server's mapper, used for converting MRTR input responses, or
	 * {@code null} for the SDK default
	 * @throws IllegalStateException if a {@code @McpComplete} method names a URI that no
	 * {@code @McpResource} template defines, such as the URI of a static resource
	 * @since 2.1.0
	 */
	public static List<SyncResourceTemplateRegistration> modernResourceTemplates(List<Object> resourceObjects,
			List<Object> completeObjects, @Nullable McpJsonMapper jsonMapper) {
		return ModernCompletionJoin.templates(modernResourceTemplates(resourceObjects, jsonMapper),
				new SpringAiSyncModernCompleteProvider(completeObjects).getResourceCompletions(),
				template -> template.template().definition().uriTemplate(),
				SyncResourceTemplateRegistration::withCompletionHandler, resourceObjects,
				ModernCompletionJoin.SYNC_TEMPLATES);
	}

	// LOGGING (CLIENT)
	public static List<SyncLoggingSpecification> loggingSpecifications(List<Object> loggingObjects) {
		return new SpringAiSyncMcpLoggingProvider(loggingObjects).getLoggingSpecifications();
	}

	// SAMPLING (CLIENT)
	public static List<SyncSamplingSpecification> samplingSpecifications(List<Object> samplingObjects) {
		return new SpringAiSyncMcpSamplingProvider(samplingObjects).getSamplingSpecifications();
	}

	// ELICITATION (CLIENT)
	public static List<SyncElicitationSpecification> elicitationSpecifications(List<Object> elicitationObjects) {
		return new SpringAiSyncMcpElicitationProvider(elicitationObjects).getElicitationSpecifications();
	}

	/**
	 * The provider of the elicitation handlers of the given objects. One provider creates
	 * the handlers for the legacy clients and those for the clients of the 2026-07-28
	 * ("modern") MCP revision from the same callbacks.
	 * @param elicitationObjects the objects with the {@code @McpElicitation} methods
	 * @return the elicitation provider
	 * @since 2.1.0
	 */
	public static SyncMcpElicitationProvider elicitationProvider(List<Object> elicitationObjects) {
		return new SpringAiSyncMcpElicitationProvider(elicitationObjects);
	}

	// PROGRESS (CLIENT)
	public static List<SyncProgressSpecification> progressSpecifications(List<Object> progressObjects) {
		return new SpringAiSyncMcpProgressProvider(progressObjects).getProgressSpecifications();
	}

	/**
	 * The provider of the progress handlers of the given objects. One provider creates
	 * the handlers for the legacy clients and those for the clients of the 2026-07-28
	 * ("modern") MCP revision from the same callbacks.
	 * @param progressObjects the objects with the {@code @McpProgress} methods
	 * @return the progress provider
	 * @since 2.1.0
	 */
	public static SyncMcpProgressProvider progressProvider(List<Object> progressObjects) {
		return new SpringAiSyncMcpProgressProvider(progressObjects);
	}

	// TOOL LIST CHANGED
	public static List<SyncToolListChangedSpecification> toolListChangedSpecifications(
			List<Object> toolListChangedObjects) {
		return new SpringAiSyncMcpToolListChangedProvider(toolListChangedObjects).getToolListChangedSpecifications();
	}

	/**
	 * The provider of the tool list changed handlers of the given objects. One provider
	 * creates the handlers for the legacy clients and those for the clients of the
	 * 2026-07-28 ("modern") MCP revision from the same callbacks.
	 * @param toolListChangedObjects the objects with the {@code @McpToolListChanged}
	 * methods
	 * @return the tool list changed provider
	 * @since 2.1.0
	 */
	public static SyncMcpToolListChangedProvider toolListChangedProvider(List<Object> toolListChangedObjects) {
		return new SpringAiSyncMcpToolListChangedProvider(toolListChangedObjects);
	}

	// RESOURCE LIST CHANGED
	public static List<SyncResourceListChangedSpecification> resourceListChangedSpecifications(
			List<Object> resourceListChangedObjects) {
		return new SpringAiSyncMcpResourceListChangedProvider(resourceListChangedObjects)
			.getResourceListChangedSpecifications();
	}

	/**
	 * The provider of the resource list changed handlers of the given objects, for the
	 * clients of both protocols.
	 * @param resourceListChangedObjects the objects with the
	 * {@code @McpResourceListChanged} methods
	 * @return the resource list changed provider
	 * @since 2.1.0
	 */
	public static SyncMcpResourceListChangedProvider resourceListChangedProvider(
			List<Object> resourceListChangedObjects) {
		return new SpringAiSyncMcpResourceListChangedProvider(resourceListChangedObjects);
	}

	// PROMPT LIST CHANGED
	public static List<SyncPromptListChangedSpecification> promptListChangedSpecifications(
			List<Object> promptListChangedObjects) {
		return new SpringAiSyncMcpPromptListChangedProvider(promptListChangedObjects)
			.getPromptListChangedSpecifications();
	}

	/**
	 * The provider of the prompt list changed handlers of the given objects, for the
	 * clients of both protocols.
	 * @param promptListChangedObjects the objects with the {@code @McpPromptListChanged}
	 * methods
	 * @return the prompt list changed provider
	 * @since 2.1.0
	 */
	public static SyncMcpPromptListChangedProvider promptListChangedProvider(List<Object> promptListChangedObjects) {
		return new SpringAiSyncMcpPromptListChangedProvider(promptListChangedObjects);
	}

	// COMPLETE
	private final static class SpringAiSyncMcpCompleteProvider extends SyncMcpCompleteProvider {

		private SpringAiSyncMcpCompleteProvider(List<Object> completeObjects) {
			super(completeObjects);
		}

		@Override
		protected Method[] doGetClassMethods(Object bean) {
			return AnnotationProviderUtil.beanMethods(bean);
		}

	}

	private final static class SpringAiSyncStatelessMcpCompleteProvider extends SyncStatelessMcpCompleteProvider {

		private SpringAiSyncStatelessMcpCompleteProvider(List<Object> completeObjects) {
			super(completeObjects);
		}

		@Override
		protected Method[] doGetClassMethods(Object bean) {
			return AnnotationProviderUtil.beanMethods(bean);
		}

	}

	// TOOL
	private final static class SpringAiSyncToolProvider extends SyncMcpToolProvider {

		private SpringAiSyncToolProvider(List<Object> toolObjects) {
			super(toolObjects);
		}

		@Override
		protected Method[] doGetClassMethods(Object bean) {
			return AnnotationProviderUtil.beanMethods(bean);
		}

	}

	private final static class SpringAiSyncStatelessToolProvider extends SyncStatelessMcpToolProvider {

		private SpringAiSyncStatelessToolProvider(List<Object> toolObjects) {
			super(toolObjects);
		}

		@Override
		protected Method[] doGetClassMethods(Object bean) {
			return AnnotationProviderUtil.beanMethods(bean);
		}

	}

	// PROMPT
	private final static class SpringAiSyncMcpPromptProvider extends SyncMcpPromptProvider {

		private SpringAiSyncMcpPromptProvider(List<Object> promptObjects) {
			super(promptObjects);
		}

		@Override
		protected Method[] doGetClassMethods(Object bean) {
			return AnnotationProviderUtil.beanMethods(bean);
		}

	}

	private final static class SpringAiSyncStatelessPromptProvider extends SyncStatelessMcpPromptProvider {

		private SpringAiSyncStatelessPromptProvider(List<Object> promptObjects) {
			super(promptObjects);
		}

		@Override
		protected Method[] doGetClassMethods(Object bean) {
			return AnnotationProviderUtil.beanMethods(bean);
		}

	}

	// RESOURCE
	private final static class SpringAiSyncMcpResourceProvider extends SyncMcpResourceProvider {

		private SpringAiSyncMcpResourceProvider(List<Object> resourceObjects) {
			super(resourceObjects);
		}

		@Override
		protected Method[] doGetClassMethods(Object bean) {
			return AnnotationProviderUtil.beanMethods(bean);
		}

	}

	private final static class SpringAiSyncStatelessResourceProvider extends SyncStatelessMcpResourceProvider {

		private SpringAiSyncStatelessResourceProvider(List<Object> resourceObjects) {
			super(resourceObjects);
		}

		@Override
		protected Method[] doGetClassMethods(Object bean) {
			return AnnotationProviderUtil.beanMethods(bean);
		}

	}

	// LOGGING (CLIENT)
	private final static class SpringAiSyncMcpLoggingProvider extends SyncMcpLoggingProvider {

		private SpringAiSyncMcpLoggingProvider(List<Object> loggingObjects) {
			super(loggingObjects);
		}

		@Override
		protected Method[] doGetClassMethods(Object bean) {
			return AnnotationProviderUtil.beanMethods(bean);
		}

	}

	// SAMPLING (CLIENT)
	private final static class SpringAiSyncMcpSamplingProvider extends SyncMcpSamplingProvider {

		private SpringAiSyncMcpSamplingProvider(List<Object> samplingObjects) {
			super(samplingObjects);
		}

		@Override
		protected Method[] doGetClassMethods(Object bean) {
			return AnnotationProviderUtil.beanMethods(bean);
		}

	}

	// ELICITATION (CLIENT)
	private final static class SpringAiSyncMcpElicitationProvider extends SyncMcpElicitationProvider {

		private SpringAiSyncMcpElicitationProvider(List<Object> elicitationObjects) {
			super(elicitationObjects);
		}

		@Override
		protected Method[] doGetClassMethods(Object bean) {
			return AnnotationProviderUtil.beanMethods(bean);
		}

	}

	// PROGRESS (CLIENT)
	private final static class SpringAiSyncMcpProgressProvider extends SyncMcpProgressProvider {

		private SpringAiSyncMcpProgressProvider(List<Object> progressObjects) {
			super(progressObjects);
		}

		@Override
		protected Method[] doGetClassMethods(Object bean) {
			return AnnotationProviderUtil.beanMethods(bean);
		}

	}

	// TOOL LIST CHANGE
	private final static class SpringAiSyncMcpToolListChangedProvider extends SyncMcpToolListChangedProvider {

		private SpringAiSyncMcpToolListChangedProvider(List<Object> toolListChangedObjects) {
			super(toolListChangedObjects);
		}

		@Override
		protected Method[] doGetClassMethods(Object bean) {
			return AnnotationProviderUtil.beanMethods(bean);
		}

	}

	// RESOURCE LIST CHANGE
	private final static class SpringAiSyncMcpResourceListChangedProvider extends SyncMcpResourceListChangedProvider {

		private SpringAiSyncMcpResourceListChangedProvider(List<Object> resourceListChangedObjects) {
			super(resourceListChangedObjects);
		}

		@Override
		protected Method[] doGetClassMethods(Object bean) {
			return AnnotationProviderUtil.beanMethods(bean);
		}

	}

	// PROMPT LIST CHANGE
	private final static class SpringAiSyncMcpPromptListChangedProvider extends SyncMcpPromptListChangedProvider {

		private SpringAiSyncMcpPromptListChangedProvider(List<Object> promptListChangedObjects) {
			super(promptListChangedObjects);
		}

		@Override
		protected Method[] doGetClassMethods(Object bean) {
			return AnnotationProviderUtil.beanMethods(bean);
		}

	}

	// MODERN (2026-07-28) SERVER
	private final static class SpringAiSyncModernToolProvider extends SyncModernMcpToolProvider {

		private SpringAiSyncModernToolProvider(List<Object> toolObjects) {
			super(toolObjects);
		}

		@Override
		protected Method[] doGetClassMethods(Object bean) {
			return AnnotationProviderUtil.beanMethods(bean);
		}

	}

	private final static class SpringAiSyncModernCompleteProvider extends SyncModernMcpCompleteProvider {

		private SpringAiSyncModernCompleteProvider(List<Object> completeObjects) {
			super(completeObjects);
		}

		@Override
		protected Method[] doGetClassMethods(Object bean) {
			return AnnotationProviderUtil.beanMethods(bean);
		}

	}

	private final static class SpringAiSyncModernPromptProvider extends SyncModernMcpPromptProvider {

		private SpringAiSyncModernPromptProvider(List<Object> promptObjects) {
			super(promptObjects);
		}

		@Override
		protected Method[] doGetClassMethods(Object bean) {
			return AnnotationProviderUtil.beanMethods(bean);
		}

	}

	private final static class SpringAiSyncModernResourceProvider extends SyncModernMcpResourceProvider {

		private SpringAiSyncModernResourceProvider(List<Object> resourceObjects) {
			super(resourceObjects);
		}

		@Override
		protected Method[] doGetClassMethods(Object bean) {
			return AnnotationProviderUtil.beanMethods(bean);
		}

	}

}
