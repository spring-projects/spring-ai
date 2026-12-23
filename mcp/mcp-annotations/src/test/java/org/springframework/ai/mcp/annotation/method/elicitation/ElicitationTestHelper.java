/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.annotation.method.elicitation;

import java.util.Map;

import io.modelcontextprotocol.spec.McpSchema.ElicitFormRequest;
import io.modelcontextprotocol.spec.McpSchema.ElicitRequest;

/**
 * Test helper for creating elicitation test data.
 *
 * @author Christian Tzolov
 */
public final class ElicitationTestHelper {

	private ElicitationTestHelper() {
	}

	/**
	 * Helper method to create a sample elicit request.
	 * @return A sample elicit request
	 */
	public static ElicitRequest createSampleRequest() {
		return ElicitFormRequest
			.builder("Please provide your input for the following task",
					Map.of("taskType", "userInput", "required", true, "description", "Enter your response"))
			.build();
	}

	/**
	 * Helper method to create a sample elicit request with custom prompt.
	 * @param prompt The prompt to use
	 * @return A sample elicit request with custom prompt
	 */
	public static ElicitRequest createSampleRequest(String prompt) {
		return ElicitFormRequest.builder(prompt, Map.of("taskType", "userInput", "required", true)).build();
	}

	/**
	 * Helper method to create a sample elicit request with custom prompt and context.
	 * @param prompt The prompt to use
	 * @param context The context to use
	 * @return A sample elicit request with custom prompt and context
	 */
	public static ElicitRequest createSampleRequest(String prompt, Map<String, Object> context) {
		return ElicitFormRequest.builder(prompt, context).build();
	}

}
