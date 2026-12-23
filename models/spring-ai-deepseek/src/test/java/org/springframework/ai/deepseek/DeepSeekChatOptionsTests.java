/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.deepseek;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import org.springframework.ai.deepseek.DeepSeekChatOptions.Builder;
import org.springframework.ai.deepseek.api.DeepSeekApi;
import org.springframework.ai.test.options.AbstractChatOptionsTests;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@link DeepSeekChatOptions}.
 *
 * @author Geng Rong
 */
class DeepSeekChatOptionsTests extends AbstractChatOptionsTests<DeepSeekChatOptions, Builder> {

	@Override
	protected Class<DeepSeekChatOptions> getConcreteOptionsClass() {
		return DeepSeekChatOptions.class;
	}

	@Override
	protected Builder readyToBuildBuilder() {
		return DeepSeekChatOptions.builder().model(DeepSeekApi.DEFAULT_CHAT_MODEL);
	}

	@Test
	void testCombineWithCollections() {
		DeepSeekApi.FunctionTool baseTool = new DeepSeekApi.FunctionTool(DeepSeekApi.FunctionTool.Type.FUNCTION,
				new DeepSeekApi.FunctionTool.Function("base-function", "", "{}"));
		DeepSeekChatOptions base = DeepSeekChatOptions.builder().tools(java.util.List.of(baseTool)).build();

		DeepSeekApi.FunctionTool overrideTool = new DeepSeekApi.FunctionTool(DeepSeekApi.FunctionTool.Type.FUNCTION,
				new DeepSeekApi.FunctionTool.Function("override-function", "", "{}"));
		DeepSeekChatOptions override = DeepSeekChatOptions.builder().tools(java.util.List.of(overrideTool)).build();

		DeepSeekChatOptions merged = base.mutate().combineWith(override.mutate()).build();

		org.assertj.core.api.Assertions.assertThat(merged.getTools()).containsExactlyInAnyOrder(baseTool, overrideTool);
	}

	@Test
	void cloneCreatesIndependentToolsList() {
		DeepSeekApi.FunctionTool tool = new DeepSeekApi.FunctionTool(DeepSeekApi.FunctionTool.Type.FUNCTION,
				new DeepSeekApi.FunctionTool.Function("function", "", "{}"));
		List<DeepSeekApi.FunctionTool> tools = new ArrayList<>();
		tools.add(tool);

		Builder source = DeepSeekChatOptions.builder().tools(tools);
		Builder clone = source.clone();
		tools.add(new DeepSeekApi.FunctionTool(DeepSeekApi.FunctionTool.Type.FUNCTION,
				new DeepSeekApi.FunctionTool.Function("other", "", "{}")));

		assertThat(clone.build().getTools()).containsExactly(tool);
	}

	@Test
	void cloneHandlesNullToolsList() {
		assertThat(DeepSeekChatOptions.builder().clone().build().getTools()).isNull();
	}

}
