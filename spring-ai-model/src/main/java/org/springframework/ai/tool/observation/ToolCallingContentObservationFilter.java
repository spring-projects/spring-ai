/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.tool.observation;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationFilter;

/**
 * An {@link ObservationFilter} to include the tool call content (input/output) in the
 * observation.
 *
 * @author Thomas Vitale
 * @since 1.0.0
 */
public class ToolCallingContentObservationFilter implements ObservationFilter {

	@Override
	public Observation.Context map(Observation.Context context) {
		if (!(context instanceof ToolCallingObservationContext toolCallingObservationContext)) {
			return context;
		}

		String toolCallArguments = toolCallingObservationContext.getToolCallArguments();
		toolCallingObservationContext
			.addHighCardinalityKeyValue(ToolCallingObservationDocumentation.HighCardinalityKeyNames.TOOL_CALL_ARGUMENTS
				.withValue(toolCallArguments));

		String toolCallResult = toolCallingObservationContext.getToolCallResult();
		if (toolCallResult != null) {
			toolCallingObservationContext
				.addHighCardinalityKeyValue(ToolCallingObservationDocumentation.HighCardinalityKeyNames.TOOL_CALL_RESULT
					.withValue(toolCallResult));
		}

		return toolCallingObservationContext;
	}

}
