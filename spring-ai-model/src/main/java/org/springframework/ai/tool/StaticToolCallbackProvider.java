/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.tool;

import java.util.List;

import org.springframework.util.Assert;

/**
 * A simple implementation of {@link ToolCallbackProvider} that maintains a static array
 * of {@link ToolCallback} objects. This provider is immutable after construction and
 * provides a straightforward way to supply a fixed set of tool callbacks to AI models.
 *
 * <p>
 * This implementation is thread-safe as it maintains an immutable array of callbacks that
 * is set during construction and cannot be modified afterwards.
 *
 * <p>
 * Example usage: <pre>{@code
 * ToolCallback callback1 = new MyFunctionCallback();
 * ToolCallback callback2 = new AnotherFunctionCallback();
 *
 * // Create provider with varargs constructor
 * ToolCallbackProvider provider1 = new StaticToolCallbackProvider(callback1, callback2);
 *
 * // Or create provider with List constructor
 * List<ToolCallback> callbacks = Arrays.asList(callback1, callback2);
 * ToolCallbackProvider provider2 = new StaticToolCallbackProvider(callbacks);
 * }</pre>
 *
 * @author Christian Tzolov
 * @since 1.0.0
 * @see ToolCallbackProvider
 * @see ToolCallback
 */
public class StaticToolCallbackProvider implements ToolCallbackProvider {

	private final ToolCallback[] toolCallbacks;

	/**
	 * Constructs a new StaticToolCallbackProvider with the specified array of function
	 * callbacks.
	 * @param toolCallbacks the array of function callbacks to be provided by this
	 * provider. Must not be null, though an empty array is permitted.
	 * @throws IllegalArgumentException if the toolCallbacks array is null
	 */
	public StaticToolCallbackProvider(ToolCallback... toolCallbacks) {
		Assert.notNull(toolCallbacks, "ToolCallbacks must not be null");
		this.toolCallbacks = toolCallbacks;
	}

	/**
	 * Constructs a new StaticToolCallbackProvider with the specified list of function
	 * callbacks. The list is converted to an array internally.
	 * @param toolCallbacks the list of function callbacks to be provided by this
	 * provider. Must not be null and must not contain null elements.
	 * @throws IllegalArgumentException if the toolCallbacks list is null or contains null
	 * elements
	 */
	public StaticToolCallbackProvider(List<? extends ToolCallback> toolCallbacks) {
		Assert.noNullElements(toolCallbacks, "toolCallbacks cannot contain null elements");
		this.toolCallbacks = toolCallbacks.toArray(new ToolCallback[0]);
	}

	/**
	 * Returns the array of function callbacks held by this provider.
	 * @return an array containing all function callbacks provided during construction.
	 * The returned array is a direct reference to the internal array, as the callbacks
	 * are expected to be immutable.
	 */
	@Override
	public ToolCallback[] getToolCallbacks() {
		return this.toolCallbacks;
	}

}
