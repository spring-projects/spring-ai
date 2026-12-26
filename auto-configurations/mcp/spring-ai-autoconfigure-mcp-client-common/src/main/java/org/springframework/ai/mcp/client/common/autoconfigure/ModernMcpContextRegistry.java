/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.client.common.autoconfigure;

import io.micrometer.context.ContextRegistry;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.jspecify.annotations.Nullable;
import reactor.util.context.ContextView;

/**
 * Loads the registry of the context-propagation library, with which Reactor restores
 * thread locals, for the modern MCP connections.
 * <p>
 * The registry is created once, by the thread that touches it first, with the accessors
 * that the context class loader of that thread sees. In an executable jar a thread of the
 * common {@code ForkJoinPool} does not see the accessor of the Reactor context. A
 * registry created there stays without it, and every request of a modern connection fails
 * from then on, on any thread.
 *
 * @author Christian Tzolov
 * @since 2.1.1
 */
final class ModernMcpContextRegistry {

	private static final Log logger = LogFactory.getLog(ModernMcpContextRegistry.class);

	private ModernMcpContextRegistry() {
	}

	/**
	 * Creates the registry with the given class loader if no thread has done so, and
	 * loads its accessors with that class loader if it does not read the Reactor context,
	 * as a registry that was created by a thread which did not see them.
	 * @param classLoader the class loader of the application
	 */
	static void load(@Nullable ClassLoader classLoader) {
		Thread thread = Thread.currentThread();
		ClassLoader original = thread.getContextClassLoader();
		thread.setContextClassLoader(classLoader);
		try {
			ContextRegistry registry = ContextRegistry.getInstance();
			if (!readsReactorContext(registry)) {
				registry.loadContextAccessors().loadThreadLocalAccessors();
			}
		}
		catch (RuntimeException ex) {
			logger.warn("The registry of the context-propagation library could not be loaded", ex);
		}
		finally {
			thread.setContextClassLoader(original);
		}
	}

	static boolean readsReactorContext(ContextRegistry registry) {
		return registry.getContextAccessors()
			.stream()
			.anyMatch(accessor -> accessor.readableType().isAssignableFrom(ContextView.class));
	}

}
