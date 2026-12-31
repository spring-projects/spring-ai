/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.annotation.method.tool.utils;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import io.modelcontextprotocol.json.McpJsonDefaults;
import io.swagger.v3.oas.annotations.media.Schema;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import org.springframework.ai.util.JacksonUtils;
import org.springframework.ai.util.JsonHelper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link McpJsonSchemaGenerator}.
 */
class McpJsonSchemaGeneratorTests {

	private static final JsonHelper jsonHelper = new JsonHelper();

	@Test
	void outputSchemaRespectsNullnessAndExplicitPresence() {
		var mapper = JacksonUtils.getDefaultJsonMapper();
		JsonNode schema = mapper
			.readTree(McpJsonSchemaGenerator.generateOutputSchema(Output.class, McpJsonDefaults.getMapper()));
		assertThat(schema.path("required").valueStream().map(JsonNode::asString)).containsExactlyInAnyOrder("id",
				"requiredNullable", "items", "tags");
		for (String name : List.of("endedAt", "requiredNullable", "optional")) {
			assertThat(schema.at("/properties/" + name + "/type").valueStream().map(JsonNode::asString))
				.containsExactlyInAnyOrder("string", "null");
		}
		assertThat(schema.at("/properties/id/type").asString()).isEqualTo("string");
		assertThat(schema.at("/properties/items/items/type").isArray()).isTrue();
		assertThat(schema.at("/properties/tags/items/type").isArray()).isTrue();
		assertThat(schema.at("/properties/other/items/type").asString()).isEqualTo("string");
	}

	@Test
	void outputSchemaValidatesSerializedAccessorsAndOptionalValues() {
		var mapper = JacksonUtils.getDefaultJsonMapper();
		for (Object value : List.of(new NullableGetter(), new WithAccessor(""), new OmittedNull("id", null),
				new OptionalNumbers(OptionalInt.empty(), OptionalLong.empty(), OptionalDouble.empty()),
				new OptionalNumbers(OptionalInt.of(1), OptionalLong.of(2), OptionalDouble.of(3.5)))) {
			JsonNode node = mapper
				.readTree(McpJsonSchemaGenerator.generateOutputSchema(value.getClass(), McpJsonDefaults.getMapper()));
			var schema = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12).getSchema(node);
			JsonNode output = mapper.valueToTree(value);
			assertThat(schema.validate(output)).as("Validating %s against %s", output, node).isEmpty();
		}
	}

	// gh-5888: when a method parameter type transitively contains a recursive type,
	// victools emits $defs nested inside the parameter sub-schema while $ref values
	// remain root-relative ("#/$defs/<Name>"). Inlining the sub-schema under
	// properties.<paramName> would otherwise leave those $refs unresolvable.
	// The generator must hoist $defs to the outer schema root.
	@Test
	void generateSchemaForMethodWithTransitivelyRecursiveParameterTypeHoistsDefs() throws Exception {
		Method method = TestMethods.class.getDeclaredMethod("searchBooksMethod", SearchRequest.class);

		String schema = McpJsonSchemaGenerator.generateForMethodInput(method);
		JsonNode schemaNode = jsonHelper.fromJson(schema, JsonNode.class);

		assertThat(schemaNode.has("$defs")).as("$defs must be hoisted to the outer schema root").isTrue();
		assertThat(schemaNode.get("$defs").has("RecursiveFilter")).isTrue();
		assertThat(schemaNode.at("/properties/request").has("$defs"))
			.as("$defs must not remain nested inside the parameter sub-schema")
			.isFalse();
		assertThat(schemaNode.at("/properties/request/properties/filters/items/$ref").asString())
			.isEqualTo("#/$defs/RecursiveFilter");
		assertThat(schemaNode.at("/$defs/RecursiveFilter/properties/filters/items/$ref").asString())
			.isEqualTo("#/$defs/RecursiveFilter");
	}

	// gh-5888: when two parameters share the same recursive type, the two
	// generated $defs entries collide on an identical key and value. The hoist
	// must reuse the single root entry; both parameters' $refs continue to
	// resolve to it.
	@Test
	void generateSchemaForMethodReusesRootDefsWhenCollidingDefsValuesAreEqual() throws Exception {
		Method method = TestMethods.class.getDeclaredMethod("sameOuterTwoParamsMethod", SearchRequest.class,
				SearchRequest.class);

		String schema = McpJsonSchemaGenerator.generateForMethodInput(method);
		JsonNode schemaNode = jsonHelper.fromJson(schema, JsonNode.class);

		assertThat(schemaNode.at("/$defs").size()).isEqualTo(1);
		assertThat(schemaNode.at("/$defs").has("RecursiveFilter")).isTrue();
		assertThat(schemaNode.at("/properties/a/properties/filters/items/$ref").asString())
			.isEqualTo("#/$defs/RecursiveFilter");
		assertThat(schemaNode.at("/properties/b/properties/filters/items/$ref").asString())
			.isEqualTo("#/$defs/RecursiveFilter");
	}

	// gh-5888: when two parameters carry different recursive types that share
	// the same simple class name, victools (with Option.PLAIN_DEFINITION_KEYS)
	// emits the same $defs key for both. First-wins would silently drop the
	// second definition and leave its $ref pointing at the first definition.
	// The hoist must rename the colliding entry and rewrite the inlined
	// sub-schema's $refs to point at the new key.
	@Test
	void generateSchemaForMethodRenamesDefsAndRewritesRefsOnSimpleNameCollision() throws Exception {
		Method method = TestMethods.class.getDeclaredMethod("collidingSimpleNameMethod", OuterA.SearchRequest.class,
				OuterB.SearchRequest.class);

		String schema = McpJsonSchemaGenerator.generateForMethodInput(method);
		JsonNode schemaNode = jsonHelper.fromJson(schema, JsonNode.class);

		assertThat(schemaNode.at("/$defs/Filter").has("properties")).isTrue();
		assertThat(schemaNode.at("/$defs/Filter_2").has("properties")).isTrue();
		assertThat(schemaNode.at("/$defs/Filter/properties").has("label")).isTrue();
		assertThat(schemaNode.at("/$defs/Filter_2/properties").has("code")).isTrue();
		assertThat(schemaNode.at("/properties/a/properties/filters/items/$ref").asString()).isEqualTo("#/$defs/Filter");
		assertThat(schemaNode.at("/properties/b/properties/filters/items/$ref").asString())
			.isEqualTo("#/$defs/Filter_2");
		assertThat(schemaNode.at("/$defs/Filter/properties/children/items/$ref").asString())
			.isEqualTo("#/$defs/Filter");
		assertThat(schemaNode.at("/$defs/Filter_2/properties/children/items/$ref").asString())
			.isEqualTo("#/$defs/Filter_2");
	}

	// gh-5888: when a sub-schema brings in several $defs entries and one of them
	// collides while a peer entry references the colliding key, the peer's $ref
	// must be rewritten too.
	@Test
	void generateSchemaForMethodRewritesPeerDefinitionRefsAfterRename() throws Exception {
		Method method = TestMethods.class.getDeclaredMethod("peerReferenceMethod", PeerA.SearchRequest.class,
				PeerB.SearchRequest.class);

		String schema = McpJsonSchemaGenerator.generateForMethodInput(method);
		JsonNode schemaNode = jsonHelper.fromJson(schema, JsonNode.class);

		assertThat(schemaNode.at("/$defs/Filter/properties").has("label")).isTrue();
		assertThat(schemaNode.at("/$defs/Filter_2/properties").has("code")).isTrue();
		assertThat(schemaNode.at("/$defs/Wrapper").has("properties")).isTrue();
		assertThat(schemaNode.at("/$defs/Wrapper/properties/filters/items/$ref").asString())
			.isEqualTo("#/$defs/Filter_2");
		assertThat(schemaNode.at("/$defs/Wrapper/properties/nested/items/$ref").asString())
			.isEqualTo("#/$defs/Wrapper");
		assertThat(schemaNode.at("/$defs/Filter_2/properties/children/items/$ref").asString())
			.isEqualTo("#/$defs/Filter_2");
	}

	@Test
	void generateForMethodInputThrowsWhenMethodIsNull() {
		assertThatThrownBy(() -> McpJsonSchemaGenerator.generateForMethodInput(null))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("method cannot be null");
	}

	@Test
	void generateFromClassProducesValidObjectSchema() {
		String schema = McpJsonSchemaGenerator.generateFromClass(SearchRequest.class);
		JsonNode schemaNode = jsonHelper.fromJson(schema, JsonNode.class);

		assertThat(schemaNode.get("type").asString()).isEqualTo("object");
		assertThat(schemaNode.has("properties")).isTrue();
	}

	@Test
	void generateFromTypeProducesValidObjectSchema() {
		String schema = McpJsonSchemaGenerator.generateFromType(SearchRequest.class);
		JsonNode schemaNode = jsonHelper.fromJson(schema, JsonNode.class);

		assertThat(schemaNode.get("type").asString()).isEqualTo("object");
		assertThat(schemaNode.has("properties")).isTrue();
	}

	@NullMarked
	record Output(String id, @Nullable @Schema(description = "When it ended") String endedAt,
			@JsonProperty(required = true) @Nullable String requiredNullable, Optional<String> optional,
			List<@Nullable String> items, @Nullable String[] tags, @Nullable List<String> other) {
	}

	@NullMarked
	record OptionalNumbers(OptionalInt count, OptionalLong total, OptionalDouble ratio) {
	}

	@NullMarked
	@JsonInclude(JsonInclude.Include.NON_NULL)
	record OmittedNull(String id, @Nullable @Schema(description = "When it ended") String endedAt) {
	}

	@NullMarked
	record WithAccessor(String status) {

		@Override
		public @Nullable String status() {
			return this.status.isEmpty() ? null : this.status;
		}

	}

	@NullMarked
	static class NullableGetter {

		private String status = "";

		public @Nullable String getStatus() {
			return this.status.isEmpty() ? null : this.status;
		}

	}

	static class TestMethods {

		public void searchBooksMethod(SearchRequest request) {
		}

		public void sameOuterTwoParamsMethod(SearchRequest a, SearchRequest b) {
		}

		public void collidingSimpleNameMethod(OuterA.SearchRequest a, OuterB.SearchRequest b) {
		}

		public void peerReferenceMethod(PeerA.SearchRequest a, PeerB.SearchRequest b) {
		}

	}

	record RecursiveFilter(String field, String operator, List<RecursiveFilter> filters) {
	}

	record SearchRequest(List<RecursiveFilter> filters, int limit) {
	}

	static class OuterA {

		record Filter(String label, List<Filter> children) {
		}

		record SearchRequest(List<Filter> filters, int limit) {
		}

	}

	static class OuterB {

		record Filter(String code, List<Filter> children) {
		}

		record SearchRequest(List<Filter> filters, int limit) {
		}

	}

	static class PeerA {

		record Filter(String label, List<Filter> children) {
		}

		record SearchRequest(List<Filter> filters) {
		}

	}

	static class PeerB {

		record Filter(String code, List<Filter> children) {
		}

		record Wrapper(List<Filter> filters, List<Wrapper> nested) {
		}

		record SearchRequest(Wrapper wrapper) {
		}

	}

}
