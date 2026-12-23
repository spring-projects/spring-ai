/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.server.webflux.autoconfigure.capabilities;

import io.modelcontextprotocol.spec.McpSchema;

import org.springframework.ai.mcp.annotation.McpElicitation;
import org.springframework.ai.mcp.annotation.context.StructuredElicitResult;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Scope;
import org.springframework.web.context.annotation.RequestScope;

@Configuration
public class McpHandlerConfiguration {

	@Bean
	ElicitationHandler elicitationHandler() {
		return new ElicitationHandler();
	}

	// Ensure that we don't blow up on non-singleton beans
	@Bean
	@Scope(scopeName = ConfigurableBeanFactory.SCOPE_PROTOTYPE)
	Foo foo() {
		return new Foo();
	}

	// Ensure that we don't blow up on non-singleton beans
	@Bean
	@RequestScope
	Bar bar(Foo foo) {
		return new Bar();
	}

	record ElicitationHandler() {

		@McpElicitation(clients = "server1")
		public StructuredElicitResult<ElicitInput> elicitationHandler(McpSchema.ElicitRequest request) {
			ElicitInput elicitData = new ElicitInput(request.message());
			return StructuredElicitResult.builder().structuredContent(elicitData).build();
		}

	}

	public record ElicitInput(String message) {
	}

	public static class Foo {

	}

	public static class Bar {

	}

}
