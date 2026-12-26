/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.annotation.provider.tool;

import java.lang.reflect.Method;
import java.util.List;

import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.util.Assert;
import org.jspecify.annotations.Nullable;

import org.springframework.ai.mcp.annotation.McpTool;

/**
 * @author Christian Tzolov
 * @author Alexandros Pappas
 * @author Vadzim Shurmialiou
 * @author Craig Walls
 */
public abstract class AbstractMcpToolProvider {

	protected final List<Object> toolObjects;

	private final McpJsonMapper defaultMapper = McpJsonDefaults.getMapper();

	protected McpJsonMapper jsonMapper = this.defaultMapper;

	public AbstractMcpToolProvider(List<Object> toolObjects) {
		Assert.notNull(toolObjects, "toolObjects cannot be null");
		this.toolObjects = toolObjects;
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

	// Preserve Spring AI's default conversions when no server mapper was supplied.
	final @Nullable McpJsonMapper toolJsonMapper() {
		McpJsonMapper mapper = getJsonMapper();
		return mapper != this.defaultMapper ? mapper : null;
	}

	// @SuppressWarnings("unchecked")
	// protected Map<String, Object> parseMeta(String metaJson) {
	// if (!Utils.hasText(metaJson)) {
	// return null;
	// }
	// return JsonParser.fromJson(metaJson, Map.class);
	// }

}
