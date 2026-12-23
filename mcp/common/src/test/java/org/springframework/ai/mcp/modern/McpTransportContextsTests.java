/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.modern;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

import io.modelcontextprotocol.common.McpTransportContext;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * @author Christian Tzolov
 */
class McpTransportContextsTests {

	@Test
	void defaultExtractorShapeIsLowerCasedWithoutProtocolHeaders() {
		McpTransportContext context = McpTransportContexts.fromHeaders(each -> {
			each.accept("X-Role", List.of("admin"));
			each.accept("x-role", List.of("auditor"));
			each.accept("Mcp-Method", List.of("tools/list"));
			each.accept("Authorization", List.of("Bearer t"));
		});

		assertThat(McpTransportContexts.headers(context)).containsOnlyKeys("x-role", "authorization");
		assertThat(McpTransportContexts.headers(context).get("x-role")).containsExactly("admin", "auditor");
		assertThat(McpTransportContexts.header(context, "X-ROLE")).isEqualTo("admin");
		assertThat(McpTransportContexts.header(context, "mcp-method")).isNull();
		assertThat(McpTransportContexts.header(context, "missing")).isNull();
	}

	@Test
	void onlyNamedHeadersAreStored() {
		Map<String, List<String>> request = Map.of("x-role", List.of("admin"), "authorization", List.of("Bearer t"),
				"mcp-session-id", List.of("s1"));
		Function<String, List<String>> lookup = name -> request.get(name.toLowerCase(Locale.ROOT));

		McpTransportContext context = McpTransportContexts
			.fromHeaders(List.of(" X-Role ", "Mcp-Session-Id", "x-missing", ""), lookup);

		assertThat(McpTransportContexts.headers(context)).containsOnlyKeys("x-role", "mcp-session-id");
		assertThat(McpTransportContexts.header(context, "X-ROLE")).isEqualTo("admin");
		assertThat(McpTransportContexts.header(context, "authorization")).isNull();
	}

	@Test
	void namedHeadersWithoutAMatchGiveTheEmptyContext() {
		Function<String, List<String>> lookup = name -> "x-role".equalsIgnoreCase(name) ? List.of("admin") : null;

		assertThat(McpTransportContexts.fromHeaders(List.of(), lookup)).isSameAs(McpTransportContext.EMPTY);
		assertThat(McpTransportContexts.fromHeaders(List.of("x-missing"), lookup)).isSameAs(McpTransportContext.EMPTY);
		assertThatIllegalArgumentException()
			.isThrownBy(() -> McpTransportContexts.fromHeaders(Arrays.asList("x-role", null), lookup))
			.withMessageContaining("names must not contain null");
	}

	@Test
	void customExtractorShapesAreRead() {
		McpTransportContext mixed = McpTransportContext.create(Map.of(McpTransportContexts.HEADERS,
				Map.of("X-Tenant", "acme", "x-roles", List.of("a", "b"), "ignored", 42)));

		assertThat(McpTransportContexts.header(mixed, "x-tenant")).isEqualTo("acme");
		assertThat(McpTransportContexts.header(mixed, "X-Roles")).isEqualTo("a");
		assertThat(McpTransportContexts.header(mixed, "ignored")).isNull();
		assertThat(McpTransportContexts.headers(mixed)).containsOnlyKeys("x-tenant", "x-roles");
	}

	@Test
	void contextWithoutHeadersIsEmpty() {
		assertThat(McpTransportContexts.headers(McpTransportContext.EMPTY)).isEmpty();
		assertThat(McpTransportContexts.header(McpTransportContext.EMPTY, "x-role")).isNull();
	}

}
