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

package org.springframework.ai.mcp.client.webflux.transport;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import reactor.core.Disposable;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import org.springframework.util.backoff.BackOffExecution;
import org.springframework.util.backoff.ExponentialBackOff;
import org.springframework.web.reactive.function.client.WebClient;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests the retry policy of {@link WebFluxSseClientTransport}.
 */
class WebFluxSseClientTransportRetryTests {

	@Test
	void retryBackOffIsCappedAtTheMaxInterval() {
		ExponentialBackOff backOff = WebFluxSseClientTransport.retryBackOff();
		BackOffExecution execution = backOff.start();
		long delay = 0;
		for (int i = 0; i < 10; i++) {
			delay = execution.nextBackOff();
		}
		assertThat(delay).as("delay after ten attempts").isEqualTo(10_000);
	}

	@Test
	void retriesAreBackedOff() throws InterruptedException {
		AtomicInteger attempts = new AtomicInteger();
		WebClient.Builder webClientBuilder = WebClient.builder()
			.baseUrl("http://localhost:1")
			.filter((request, next) -> {
				attempts.incrementAndGet();
				return Mono.error(new IOException("simulated connection reset"));
			});
		WebFluxSseClientTransport transport = WebFluxSseClientTransport.builder(webClientBuilder).build();
		Disposable subscription = transport.eventStream().subscribeOn(Schedulers.boundedElastic()).subscribe(event -> {
		}, error -> {
		});
		try {
			Thread.sleep(1000);
		}
		finally {
			subscription.dispose();
		}
		// Without a backoff the stream reconnects as fast as the failure comes back,
		// which
		// is hundreds of attempts per second.
		assertThat(attempts.get()).as("retry attempts in one second").isLessThan(10);
	}

}
