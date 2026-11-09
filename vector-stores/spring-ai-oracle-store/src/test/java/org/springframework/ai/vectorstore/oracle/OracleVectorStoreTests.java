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

package org.springframework.ai.vectorstore.oracle;

import java.io.ByteArrayInputStream;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import oracle.sql.json.OracleJsonFactory;
import org.junit.jupiter.api.Test;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link OracleVectorStore}.
 *
 * @author Dimitar Proynov
 */
class OracleVectorStoreTests {

	private final OracleVectorStore vectorStore = OracleVectorStore
		.builder(new JdbcTemplate(), mock(EmbeddingModel.class))
		.build();

	@Test
	void toJsonUsesSeparateBufferPerCall() throws Exception {
		CountDownLatch serializing = new CountDownLatch(1);
		CountDownLatch resume = new CountDownLatch(1);
		Map<String, Object> blocking = new LinkedHashMap<>(Map.of("tenant", "tenant-A")) {

			@Override
			public Object get(Object key) {
				serializing.countDown();
				await(resume);
				return super.get(key);
			}

		};

		// Pause the first call while it serializes and run a second call in between.
		CompletableFuture<byte[]> first = CompletableFuture.supplyAsync(() -> this.vectorStore.toJson(blocking));
		await(serializing);
		byte[] second = this.vectorStore.toJson(Map.of("tenant", "tenant-B"));
		resume.countDown();

		assertThat(tenant(first.get(10, TimeUnit.SECONDS))).isEqualTo("tenant-A");
		assertThat(tenant(second)).isEqualTo("tenant-B");
	}

	private static void await(CountDownLatch latch) {
		try {
			assertThat(latch.await(10, TimeUnit.SECONDS)).isTrue();
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException(ex);
		}
	}

	private static String tenant(byte[] oson) {
		return new OracleJsonFactory().createJsonBinaryValue(new ByteArrayInputStream(oson))
			.asJsonObject()
			.getString("tenant");
	}

}
