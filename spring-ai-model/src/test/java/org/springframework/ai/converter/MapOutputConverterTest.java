/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.converter;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MapOutputConverterTest {

	private MapOutputConverter mapOutputConverter;

	@BeforeEach
	void setUp() {
		this.mapOutputConverter = new MapOutputConverter();
	}

	@Test
	void jsonWithWhitespace() {
		String json = "{\"name\" : \"Spring\", \"version\" : 2}";
		Map<String, Object> map = this.mapOutputConverter.convert(json);
		assertThat(map).containsEntry("name", "Spring").containsEntry("version", 2);
	}

	@Test
	void jsonWithLineBreaks() {
		String json = """
				{
				"name" : "Spring",
				"version" : 2
				}
				""";
		Map<String, Object> map = this.mapOutputConverter.convert(json);
		assertThat(map).containsEntry("name", "Spring").containsEntry("version", 2);
	}

	@Test
	void jsonWrappedInCodeFence() {
		String json = "```json\n{\"name\":\"Spring\",\"version\":2}\n```";
		Map<String, Object> map = this.mapOutputConverter.convert(json);
		assertThat(map).containsEntry("name", "Spring").containsEntry("version", 2);
	}

	@Test
	void jsonWithNestedObjectsAndArrays() {
		String json = """
				{"user": {"name": "joo"}, "tags": ["a", "b"]}
				""";
		Map<String, Object> map = this.mapOutputConverter.convert(json);
		assertThat(map.get("user")).isEqualTo(Map.of("name", "joo"));
		assertThat(map.get("tags")).isEqualTo(List.of("a", "b"));
	}

	@Test
	void formatMentionsHashMap() {
		String format = this.mapOutputConverter.getFormat();
		assertThat(format).contains("JSON").contains("java.util.HashMap");
	}

}
