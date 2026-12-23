/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.tool.augment;

import org.jspecify.annotations.Nullable;

import org.springframework.ai.tool.definition.ToolDefinition;

/**
 * An event that encapsulates the augmented arguments extracted from a tool input, along
 * with the associated tool definition and raw input data.
 *
 * @param <T> The type of the augmented arguments record.
 * @param toolDefinition The tool definition associated with the event.
 * @param rawInput The raw input data as a string.
 * @param arguments The augmented arguments extracted from the input.
 * @author Christian Tzolov
 */
public record AugmentedArgumentEvent<T>(ToolDefinition toolDefinition, String rawInput, @Nullable T arguments) {
}
