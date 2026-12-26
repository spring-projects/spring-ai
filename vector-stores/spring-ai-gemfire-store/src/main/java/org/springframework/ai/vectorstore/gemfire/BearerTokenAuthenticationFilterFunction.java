/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.gemfire;

import reactor.core.publisher.Mono;

import org.springframework.web.reactive.function.client.ClientRequest;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.ExchangeFilterFunction;
import org.springframework.web.reactive.function.client.ExchangeFunction;

public class BearerTokenAuthenticationFilterFunction implements ExchangeFilterFunction {

	private final String token;

	public BearerTokenAuthenticationFilterFunction(String token) {
		this.token = token;
	}

	@Override
	public Mono<ClientResponse> filter(ClientRequest request, ExchangeFunction next) {
		ClientRequest filteredRequest = ClientRequest.from(request)
			.headers(headers -> headers.setBearerAuth(this.token))
			.build();
		return next.exchange(filteredRequest);
	}

}
