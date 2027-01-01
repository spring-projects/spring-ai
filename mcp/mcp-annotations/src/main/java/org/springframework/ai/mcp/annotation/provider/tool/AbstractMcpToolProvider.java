/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.annotation.provider.tool;

import java.lang.reflect.Method;
import java.util.List;
import java.util.function.Predicate;

import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.util.Assert;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.core.KotlinDetector;
import org.springframework.core.MethodParameter;
import org.springframework.core.Nullness;
import org.springframework.core.ReactiveAdapterRegistry;
import org.springframework.util.ClassUtils;

/**
 * @author Christian Tzolov
 * @author Alexandros Pappas
 * @author Vadzim Shurmialiou
 * @author Craig Walls
 */
public abstract class AbstractMcpToolProvider {

	private static final Log logger = LogFactory.getLog(AbstractMcpToolProvider.class);

	protected final List<Object> toolObjects;

	protected McpJsonMapper jsonMapper = McpJsonDefaults.getMapper();

	public AbstractMcpToolProvider(List<Object> toolObjects) {
		Assert.notNull(toolObjects, "toolObjects cannot be null");
		this.toolObjects = toolObjects;
	}

	static Predicate<Method> asyncReturnType(Predicate<Method> nonSuspending) {
		return method -> {
			if (!KotlinDetector.isSuspendingFunction(method)) {
				return nonSuspending.test(method);
			}
			if (!KotlinDetector.isKotlinReflectPresent() || !ClassUtils.isPresent("kotlinx.coroutines.reactor.MonoKt",
					AbstractMcpToolProvider.class.getClassLoader())) {
				logger.warn("Skipping " + method
						+ ": suspending tools require kotlin-reflect and kotlinx-coroutines-reactor");
				return false;
			}
			Class<?> returnType = new MethodParameter(method, -1).getParameterType();
			if (ReactiveAdapterRegistry.getSharedInstance().getAdapter(returnType) != null) {
				logger.warn("Skipping " + method + ": a suspending tool should return the result directly");
				return false;
			}
			return true;
		};
	}

	static boolean shouldGenerateOutputSchema(McpTool annotation, Method method) {
		// A nullable result cannot always supply the structured content required by an
		// output schema.
		return annotation.generateOutputSchema() && (!KotlinDetector.isSuspendingFunction(method)
				|| Nullness.forMethodReturnType(method) != Nullness.NULLABLE);
	}

	protected Method[] doGetClassMethods(Object bean) {
		return bean.getClass().getDeclaredMethods();
	}

	protected McpTool doGetMcpToolAnnotation(Method method) {
		return method.getAnnotation(McpTool.class);
	}

	/**
	 * @deprecated no longer consulted. Exception handling now follows the {@code @Tool}
	 * contract based on the exception type, so the returned value has no effect. Retained
	 * for backward compatibility. Will be removed in 2.1.0.
	 */
	@Deprecated
	protected Class<? extends Throwable> doGetToolCallException() {
		return Exception.class;
	}

	public void setJsonMapper(McpJsonMapper jsonMapper) {
		this.jsonMapper = jsonMapper;
	}

	public McpJsonMapper getJsonMapper() {
		return this.jsonMapper;
	}

	// @SuppressWarnings("unchecked")
	// protected Map<String, Object> parseMeta(String metaJson) {
	// if (!Utils.hasText(metaJson)) {
	// return null;
	// }
	// return JsonParser.fromJson(metaJson, Map.class);
	// }

}
