/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.azure;

import java.util.Map;

import org.junit.jupiter.api.Test;

import org.springframework.ai.util.JacksonUtils;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link AzureVectorStore} metadata serialization and deserialization,
 * covering both {@link AzureVectorStore#parseMetadataToMutable(String)} and the Jackson
 * serialization used in {@code doAdd}.
 *
 * @author Jinwoo Lee
 * @author Ilayaperumal Gopinathan
 */
class AzureVectorStoreMetadataTests {

	@Test
	void returnsMutableMapForBlankOrNull() {
		Map<String, Object> m1 = AzureVectorStore.parseMetadataToMutable(null);
		m1.put("distance", 0.1);
		assertThat(m1).containsEntry("distance", 0.1);

		Map<String, Object> m2 = AzureVectorStore.parseMetadataToMutable("");
		m2.put("distance", 0.2);
		assertThat(m2).containsEntry("distance", 0.2);

		Map<String, Object> m3 = AzureVectorStore.parseMetadataToMutable("   ");
		m3.put("distance", 0.3);
		assertThat(m3).containsEntry("distance", 0.3);
	}

	@Test
	void wrapsParsedJsonInLinkedHashMapSoItIsMutable() {
		Map<String, Object> map = AzureVectorStore.parseMetadataToMutable("{\"k\":\"v\"}");
		assertThat(map).containsEntry("k", "v");
		map.put("distance", 0.4);
		assertThat(map).containsEntry("distance", 0.4);
	}

	@Test
	void returnsEmptyMutableMapForInvalidJson() {
		Map<String, Object> map = AzureVectorStore.parseMetadataToMutable("not-valid-json");
		assertThat(map).isEmpty();
		map.put("distance", 0.5);
		assertThat(map).containsEntry("distance", 0.5);
	}

	@Test
	void roundTripPreservesMultipleValueTypes() throws Exception {
		Map<String, Object> original = Map.of("name", "test", "version", 3, "enabled", Boolean.FALSE, "score", 0.7);
		String json = JacksonUtils.getDefaultJsonMapper().writeValueAsString(original);
		Map<String, Object> restored = AzureVectorStore.parseMetadataToMutable(json);
		assertThat(restored).containsEntry("name", "test")
			.containsEntry("version", 3)
			.containsEntry("enabled", Boolean.FALSE)
			.containsEntry("score", 0.7);
		restored.put("distance", 0.1);
		assertThat(restored).containsEntry("distance", 0.1);
	}

}
