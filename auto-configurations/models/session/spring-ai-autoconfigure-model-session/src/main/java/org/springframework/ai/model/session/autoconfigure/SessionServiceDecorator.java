/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.session.autoconfigure;

import org.springframework.ai.session.SessionService;

/**
 * Wraps the auto-configured {@link SessionService} in another one. Every bean of this
 * type is applied, in bean order, to the service {@link SessionServiceAutoConfiguration}
 * creates, so a cross-cutting concern such as authorization is added explicitly rather
 * than by post-processing every {@code SessionService} bean. A {@code SessionService} the
 * application defines itself is left alone.
 *
 * @author Christian Tzolov
 * @since 2.1.0
 */
@FunctionalInterface
public interface SessionServiceDecorator {

	/**
	 * Returns the service to expose in place of the given one.
	 * @param sessionService the service built so far
	 * @return the decorated service
	 */
	SessionService decorate(SessionService sessionService);

}
