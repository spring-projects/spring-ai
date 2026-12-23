/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.model.observation;

import java.util.List;
import java.util.function.Consumer;

import io.micrometer.observation.Observation;
import io.micrometer.observation.Observation.Context;
import io.micrometer.observation.ObservationHandler;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.handler.TracingObservationHandler.TracingContext;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import org.springframework.util.Assert;

/**
 * An {@link ObservationHandler} that logs errors using a {@link Tracer}.
 *
 * @author Christian Tzolov
 * @since 1.0.0
 */
@SuppressWarnings({ "rawtypes", "null" })
public class ErrorLoggingObservationHandler implements ObservationHandler {

	private static final Log logger = LogFactory.getLog(ErrorLoggingObservationHandler.class);

	private final Tracer tracer;

	private final List<Class<? extends Observation.Context>> supportedContextTypes;

	private final Consumer<Context> errorConsumer;

	public ErrorLoggingObservationHandler(Tracer tracer,
			List<Class<? extends Observation.Context>> supportedContextTypes) {
		this(tracer, supportedContextTypes, context -> logger.error("Traced Error: ", context.getError()));
	}

	public ErrorLoggingObservationHandler(Tracer tracer,
			List<Class<? extends Observation.Context>> supportedContextTypes, Consumer<Context> errorConsumer) {

		Assert.notNull(tracer, "Tracer must not be null");
		Assert.notNull(supportedContextTypes, "SupportedContextTypes must not be null");
		Assert.notNull(errorConsumer, "ErrorConsumer must not be null");

		this.tracer = tracer;
		this.supportedContextTypes = supportedContextTypes;
		this.errorConsumer = errorConsumer;
	}

	@Override
	public boolean supportsContext(Context context) {
		return (context == null) ? false : this.supportedContextTypes.stream().anyMatch(clz -> clz.isInstance(context));
	}

	@Override
	public void onError(Context context) {
		if (context != null) {
			TracingContext tracingContext = context.get(TracingContext.class);
			if (tracingContext != null) {
				try (var val = this.tracer.withSpan(tracingContext.getSpan())) {
					this.errorConsumer.accept(context);
				}
			}
		}
	}

}
