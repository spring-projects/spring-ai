/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

/**
 * Core support for Model Context Protocol (MCP) integration in Spring AI.
 * <p>
 * This package provides the foundational classes and utilities for integrating MCP with
 * Spring AI's tool system. It includes:
 * <ul>
 * <li>Tool callback implementations for both synchronous and asynchronous MCP
 * operations</li>
 * <li>Tool callback providers that discover and expose MCP tools</li>
 * <li>Utility classes for converting between Spring AI and MCP tool representations</li>
 * <li>Support for customizing MCP client behavior</li>
 * </ul>
 * <p>
 * The classes in this package enable seamless integration between Spring AI applications
 * and MCP servers, allowing language models to discover and invoke tools through a
 * standardized protocol.
 *
 * @author Christian Tzolov
 * @since 1.0.0
 */
@NullMarked
package org.springframework.ai.mcp;

import org.jspecify.annotations.NullMarked;
