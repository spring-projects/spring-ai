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
