/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.observation;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationHandler;
import io.micrometer.tracing.CurrentTraceContext;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.handler.TracingObservationHandler;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests for {@link TracingAwareLoggingObservationHandler}.
 *
 * @author Jonatan Ivanov
 */
@ExtendWith(MockitoExtension.class)
class TracingAwareLoggingObservationHandlerTests {

	@Mock
	private ObservationHandler<Observation.Context> delegate;

	@Mock
	private Tracer tracer;

	@InjectMocks
	private TracingAwareLoggingObservationHandler<Observation.Context> handler;

	@Test
	void callsShouldBeDelegated() {
		Observation.Context context = new Observation.Context();
		context.put(TracingObservationHandler.TracingContext.class, new TracingObservationHandler.TracingContext());

		this.handler.onStart(context);
		verify(this.delegate).onStart(context);

		this.handler.onError(context);
		verify(this.delegate).onError(context);

		Observation.Event event = Observation.Event.of("test");
		this.handler.onEvent(event, context);
		verify(this.delegate).onEvent(event, context);

		this.handler.onScopeOpened(context);
		verify(this.delegate).onScopeOpened(context);

		this.handler.onStop(context);
		verify(this.delegate).onStop(context);

		this.handler.onScopeClosed(context);
		verify(this.delegate).onScopeClosed(context);

		this.handler.onScopeReset(context);
		verify(this.delegate).onScopeReset(context);

		this.handler.supportsContext(context);
		verify(this.delegate).supportsContext(context);
	}

	@Test
	void spanShouldBeAvailableOnStop() {
		Observation.Context observationContext = new Observation.Context();
		TracingObservationHandler.TracingContext tracingContext = new TracingObservationHandler.TracingContext();
		observationContext.put(TracingObservationHandler.TracingContext.class, tracingContext);

		Span span = mock(Span.class);
		tracingContext.setSpan(span);
		TraceContext traceContext = mock(TraceContext.class);
		CurrentTraceContext currentTraceContext = mock(CurrentTraceContext.class);
		CurrentTraceContext.Scope scope = mock(CurrentTraceContext.Scope.class);

		when(span.context()).thenReturn(traceContext);
		when(this.tracer.currentTraceContext()).thenReturn(currentTraceContext);
		when(currentTraceContext.maybeScope(traceContext)).thenReturn(scope);

		this.handler.onStop(observationContext);

		verify(scope).close();
		verify(currentTraceContext).maybeScope(traceContext);
		verify(this.delegate).onStop(observationContext);
	}

}
