/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

/**
 * Provides converters for transforming AI model text outputs into structured Java types.
 *
 * <p>
 * The output of AI models traditionally arrives as a {@code String}, even if you ask for
 * the reply to be in JSON. This package provides specialized converters that employ
 * meticulously crafted prompts and parsing logic to convert text responses into usable
 * data structures for application integration.
 *
 * <p>
 * For detailed documentation and usage examples, see the <a href=
 * "https://docs.spring.io/spring-ai/reference/api/structured-output-converter.html">Structured
 * Output Converter Reference Guide</a>.
 */
@NullMarked
package org.springframework.ai.converter;

import org.jspecify.annotations.NullMarked;
