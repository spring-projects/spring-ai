/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.annotation.context;

import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DefaultMetaProviderTest {

	@Test
	void testGetMetaReturningNull() {

		DefaultMetaProvider provider = new DefaultMetaProvider();

		Map<String, Object> actual = provider.getMeta();

		assertThat(actual).isNull();
	}

}
