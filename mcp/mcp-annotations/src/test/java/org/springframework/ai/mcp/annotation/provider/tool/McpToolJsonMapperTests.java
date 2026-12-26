/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.annotation.provider.tool;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.json.jackson3.JacksonMcpJsonMapper;
import io.modelcontextprotocol.modern.JsonRpc.JSONRPCRequest;
import io.modelcontextprotocol.modern.McpSchema;
import io.modelcontextprotocol.modern.McpSchema.Implementation;
import io.modelcontextprotocol.modern.McpSchema.MetaKeys;
import io.modelcontextprotocol.modern.server.McpServer;
import io.modelcontextprotocol.modern.server.McpTransportResponse;
import io.modelcontextprotocol.modern.server.feature.ToolsFeature;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;

import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.spring.AsyncMcpAnnotationProviders;
import org.springframework.ai.mcp.annotation.spring.SyncMcpAnnotationProviders;
import org.springframework.ai.mcp.modern.InMemorySyncToolRepository;

import static org.assertj.core.api.Assertions.assertThat;

class McpToolJsonMapperTests {

	@Test
	void configuredMapperBindsGenericAndSimpleArgumentsAndSerializesResults() {
		SyncMcpToolProvider provider = new SyncMcpToolProvider(List.of(new PersonTool()));
		provider.setJsonMapper(mapper());

		assertResult(provider.getToolSpecifications().get(0).callHandler().apply(null, request()));
	}

	@Test
	void configuredMapperIsUsedByAllLegacyToolFactories() {
		List<Object> tools = List.of(new PersonTool());
		McpJsonMapper mapper = mapper();
		assertResult(SyncMcpAnnotationProviders.toolSpecifications(tools, mapper)
			.get(0)
			.callHandler()
			.apply(null, request()));
		assertResult(SyncMcpAnnotationProviders.statelessToolSpecifications(tools, mapper)
			.get(0)
			.callHandler()
			.apply(null, request()));
		List<Object> asyncTools = List.of(new AsyncPersonTool());
		assertResult(AsyncMcpAnnotationProviders.toolSpecifications(asyncTools, mapper)
			.get(0)
			.callHandler()
			.apply(null, request())
			.block());
		assertResult(AsyncMcpAnnotationProviders.statelessToolSpecifications(asyncTools, mapper)
			.get(0)
			.callHandler()
			.apply(null, request())
			.block());
	}

	@Test
	void nullExclusionDoesNotRemoveExplicitNullArguments() {
		JsonMapper jsonMapper = JsonMapper.builder()
			.changeDefaultPropertyInclusion(inclusion -> JsonInclude.Value.construct(JsonInclude.Include.NON_NULL,
					JsonInclude.Include.NON_NULL))
			.build();
		McpJsonMapper mapper = new JacksonMcpJsonMapper(jsonMapper);
		Map<String, Object> explicitNull = Collections.singletonMap("name", null);
		var tool = SyncMcpAnnotationProviders.toolSpecifications(List.of(new PatchTools()), mapper).get(0);
		var response = tool.callHandler()
			.apply(null, new CallToolRequest("patch", Map.of("values", explicitNull, "value", explicitNull)));
		assertThat(response.isError()).as("response %s", response).isFalse();
		assertThat(((TextContent) response.content().get(0)).text()).isEqualTo("present");
	}

	@Test
	void acceptsJsonEncodedObjectAndListArguments() {
		var tool = SyncMcpAnnotationProviders.toolSpecifications(List.of(new PersonTool()), mapper()).get(0);
		assertResult(tool.callHandler()
			.apply(null, new CallToolRequest("person",
					Map.of("people", "[{\"first_name\":\"Ada\"}]", "other", "{\"first_name\":\"Grace\"}"))));
	}

	@Test
	void configuredMapperSerializesTextResultsAndPreservesLiteralStrings() {
		var tool = SyncMcpAnnotationProviders.toolSpecifications(List.of(new TextTool()), mapper()).get(0);
		var result = tool.callHandler().apply(null, new CallToolRequest("text", Map.of("name", "123")));
		assertThat(((TextContent) result.content().get(0)).text()).isEqualTo("{\"first_name\":\"123\"}");
	}

	@Test
	void schemasAndCallsUseConfiguredNamesWithoutContaminatingTheDefaultCache() {
		assertThat(invoke(mapper(), request().arguments())).isEqualTo(Map.of("first_name", "Ada Grace"));
		Map<String, Object> standard = Map.of("people", List.of(Map.of("firstName", "Ada")), "other",
				Map.of("firstName", "Grace"));
		assertThat(invoke(new JacksonMcpJsonMapper(JsonMapper.shared()), standard))
			.isEqualTo(Map.of("firstName", "Ada Grace"));
	}

	@Test
	void configuredMapperIsUsedByModernTools() {
		SimpleModule module = new SimpleModule().addDeserializer(Person.class, new ValueDeserializer<Person>() {
			@Override
			public Person deserialize(JsonParser parser, DeserializationContext context) {
				JsonNode node = parser.readValueAsTree();
				return new Person(node.get("firstName").asString().toUpperCase(Locale.ROOT));
			}
		});
		McpJsonMapper mapper = new JacksonMcpJsonMapper(JsonMapper.builder().addModule(module).build());
		Map<String, Object> arguments = Map.of("people", List.of(Map.of("firstName", "Ada")), "other",
				Map.of("firstName", "Grace"));
		assertThat(invoke(mapper, arguments)).isEqualTo(Map.of("firstName", "ADA GRACE"));
	}

	@SuppressWarnings("unchecked")
	private static Object invoke(McpJsonMapper mapper, Map<String, Object> arguments) {
		McpServer server = McpServer.builder()
			.jsonMapper(mapper)
			.serverInfo(Implementation.builder("test", "1").build())
			.feature(ToolsFeature.ofSync(InMemorySyncToolRepository.builder()
				.tools(SyncMcpAnnotationProviders.modernTools(List.of(new PersonTool()), mapper))
				.build()))
			.build();
		Map<String, Object> meta = Map.of(MetaKeys.PROTOCOL_VERSION, McpSchema.LATEST_PROTOCOL_VERSION,
				MetaKeys.CLIENT_CAPABILITIES, Map.of());
		Map<String, Object> params = Map.of("_meta", meta, "name", "person", "arguments", arguments);
		McpTransportResponse response = server
			.handleBlocking(McpTransportContext.EMPTY, new JSONRPCRequest(McpSchema.METHOD_TOOLS_CALL, 1, params))
			.block();
		Map<String, Object> result = (Map<String, Object>) ((McpTransportResponse.Result) response).response().result();
		assertThat(result.get("isError")).as("tool response %s", result).isNotEqualTo(true);
		return result.get("structuredContent");
	}

	private static McpJsonMapper mapper() {
		return new JacksonMcpJsonMapper(
				JsonMapper.builder().propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE).build());
	}

	private static CallToolRequest request() {
		return new CallToolRequest("person",
				Map.of("people", List.of(Map.of("first_name", "Ada")), "other", Map.of("first_name", "Grace")));
	}

	private static void assertResult(CallToolResult result) {
		assertThat(result.isError()).isNotEqualTo(true);
		assertThat(result.structuredContent()).isEqualTo(Map.of("first_name", "Ada Grace"));
	}

	record RequiredValue(@JsonProperty(required = true) String name) {
	}

	static class PatchTools {

		@McpTool(name = "patch", description = "Checks for explicit nulls")
		String patch(Map<String, Object> values, RequiredValue value) {
			return values.containsKey("name") && value.name() == null ? "present" : "missing";
		}

	}

	static class TextTool {

		@McpTool(name = "text", description = "Returns a person as JSON", generateOutputSchema = false)
		Person text(String name) {
			return new Person(name);
		}

	}

	static class PersonTool {

		@McpTool(name = "person", description = "Combines names", generateOutputSchema = true)
		Person person(List<Person> people, Person other) {
			return new Person(people.get(0).firstName() + " " + other.firstName());
		}

	}

	static class AsyncPersonTool {

		@McpTool(name = "person", description = "Combines names", generateOutputSchema = true)
		Mono<Person> person(List<Person> people, Person other) {
			return Mono.just(new Person(people.get(0).firstName() + " " + other.firstName()));
		}

	}

	record Person(String firstName) {
	}

}
