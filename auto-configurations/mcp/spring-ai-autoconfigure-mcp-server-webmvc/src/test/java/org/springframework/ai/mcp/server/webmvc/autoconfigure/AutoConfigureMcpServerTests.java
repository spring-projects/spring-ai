/*
 * Copyright 2023-present the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.springframework.ai.mcp.server.webmvc.autoconfigure;

import org.junit.jupiter.api.Test;

import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest
@ContextConfiguration(classes = AutoConfigureMcpServerTests.GreetingTools.class)
@AutoConfigureMcpServer
class AutoConfigureMcpServerTests {

	@Test
	void listsAndCallsAnnotatedTool(@Autowired MockMvc mockMvc) throws Exception {
		mockMvc.perform(post("/mcp").contentType(MediaType.APPLICATION_JSON)
			.accept(MediaType.APPLICATION_JSON, MediaType.TEXT_EVENT_STREAM)
			.content("""
					{"jsonrpc":"2.0","id":1,"method":"tools/list","params":{}}
					"""))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.result.tools[0].name").value("greet"))
			.andExpect(jsonPath("$.result.tools[0].description").value("Say hello"));

		mockMvc.perform(post("/mcp").contentType(MediaType.APPLICATION_JSON)
			.accept(MediaType.APPLICATION_JSON, MediaType.TEXT_EVENT_STREAM)
			.content("""
					{"jsonrpc":"2.0","id":2,"method":"tools/call","params":{"name":"greet","arguments":{}}}
					"""))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.result.content[0].text").value("Hello"));
	}

	static class GreetingTools {

		@McpTool(description = "Say hello")
		public String greet() {
			return "Hello";
		}

	}

}
