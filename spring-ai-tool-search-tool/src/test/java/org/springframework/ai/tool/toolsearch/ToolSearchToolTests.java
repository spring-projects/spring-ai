/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.tool.toolsearch;

import org.junit.jupiter.api.Test;

import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.ai.tool.toolsearch.index.regex.RegexToolIndex;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ToolSearchTool}.
 *
 * @author Christian Tzolov
 */
class ToolSearchToolTests {

	/**
	 * Regression guard for the {@code -parameters} javac flag being dropped by a
	 * {@code compilerArgs} merge bug (see root {@code pom.xml}, {@code java-compile}
	 * execution). Without {@code -parameters}, reflection-based schema generation falls
	 * back to synthetic names ({@code arg0}, {@code arg1}, ...) instead of the method's
	 * declared parameter names, and OpenAI's strict-schema validation then rejects the
	 * tool definition because the (also synthetically-named) optional parameters are
	 * missing from "required".
	 */
	@Test
	void inputSchemaUsesDeclaredParameterNamesNotSyntheticOnes() throws Exception {
		try (RegexToolIndex toolIndex = new RegexToolIndex()) {
			ToolCallback toolSearchToolCallback = MethodToolCallbackProvider.builder()
				.toolObjects(new ToolSearchTool(toolIndex, null))
				.build()
				.getToolCallbacks()[0];

			String schema = toolSearchToolCallback.getToolDefinition().inputSchema();

			assertThat(schema).contains("\"query\"", "\"maxResults\"", "\"categoryFilter\"")
				.doesNotContain("\"arg0\"", "\"arg1\"", "\"arg2\"");
			// toolContext is a ToolContext parameter, injected at invocation time rather
			// than supplied by the model, so it must not appear in the schema at all.
			assertThat(schema).doesNotContain("\"toolContext\"", "\"arg3\"");
		}
	}

}
