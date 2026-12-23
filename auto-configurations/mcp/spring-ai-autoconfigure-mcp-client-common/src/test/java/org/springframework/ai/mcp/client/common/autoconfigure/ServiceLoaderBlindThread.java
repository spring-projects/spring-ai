/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.client.common.autoconfigure;

import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import io.modelcontextprotocol.json.McpJsonDefaults;

/**
 * Runs an action on a thread whose context class loader sees no service of the
 * application, as a thread of the common {@code ForkJoinPool} of an executable jar does
 * not see the nested jars. A JSON mapper that is looked up with the {@code ServiceLoader}
 * on such a thread is not found.
 *
 * @author Christian Tzolov
 */
final class ServiceLoaderBlindThread {

	private ServiceLoaderBlindThread() {
	}

	static <T> T call(Supplier<T> action) throws InterruptedException {
		// Drops the default mapper that the MCP SDK may have looked up already, so
		// that a lookup on this thread starts again.
		new McpJsonDefaults();

		AtomicReference<T> result = new AtomicReference<>();
		AtomicReference<Throwable> failure = new AtomicReference<>();
		Thread thread = new Thread(() -> {
			try {
				result.set(action.get());
			}
			catch (Throwable ex) {
				failure.set(ex);
			}
		});
		thread.setContextClassLoader(new ClassLoader(null) {
		});
		thread.start();
		thread.join();

		if (failure.get() != null) {
			throw new AssertionError("The action failed on a thread that cannot see the services", failure.get());
		}
		return result.get();
	}

}
