/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.annotation;

/**
 * A client capability that a tool, prompt or resource cannot work without. Used in
 * {@link McpTool#requiredCapabilities()}, {@link McpPrompt#requiredCapabilities()} and
 * {@link McpResource#requiredCapabilities()}.
 * <p>
 * On a 2026-07-28 ("modern") MCP server a client declares its capabilities in every
 * request, and the server may only ask for input whose capability the request declares.
 *
 * @author Christian Tzolov
 * @since 2.1.0
 */
public enum McpClientCapability {

	/**
	 * Form mode elicitation ({@code elicitation.form}): the method asks the user for
	 * structured input.
	 */
	ELICITATION_FORM,

	/**
	 * URL mode elicitation ({@code elicitation.url}): the method sends the user to a URL.
	 */
	ELICITATION_URL,

	/**
	 * Sampling ({@code sampling}): the method asks the client's model for a completion.
	 */
	SAMPLING,

	/**
	 * Roots ({@code roots}): the method asks the client for its root URIs.
	 */
	ROOTS

}
