/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.server.webmvc.transport;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import org.springframework.http.HttpHeaders;
import org.springframework.web.servlet.function.ServerRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HeaderUtilsTests {

	@Test
	void collectHeaders() {
		ServerRequest request = mock(ServerRequest.class);
		ServerRequest.Headers headers = mock(ServerRequest.Headers.class);
		HttpHeaders httpHeaders = new HttpHeaders();
		httpHeaders.add("Content-Type", "application/json");
		httpHeaders.add("Authorization", "Bearer token");
		httpHeaders.add("Custom-Header", "value1");
		httpHeaders.add("Custom-Header", "value2");

		when(request.headers()).thenReturn(headers);
		when(headers.asHttpHeaders()).thenReturn(httpHeaders);
		when(headers.header("Content-Type")).thenReturn(List.of("application/json"));
		when(headers.header("Authorization")).thenReturn(List.of("Bearer token"));
		when(headers.header("Custom-Header")).thenReturn(List.of("value1", "value2"));

		Map<String, List<String>> result = HeaderUtils.collectHeaders(request);

		assertThat(result).hasSize(3);
		assertThat(result).containsEntry("content-type", List.of("application/json"));
		assertThat(result).containsEntry("authorization", List.of("Bearer token"));
		assertThat(result).containsEntry("custom-header", List.of("value1", "value2"));
	}

	@Test
	void collectHeadersEmpty() {
		ServerRequest request = mock(ServerRequest.class);
		ServerRequest.Headers headers = mock(ServerRequest.Headers.class);
		HttpHeaders httpHeaders = new HttpHeaders();

		when(request.headers()).thenReturn(headers);
		when(headers.asHttpHeaders()).thenReturn(httpHeaders);

		Map<String, List<String>> result = HeaderUtils.collectHeaders(request);

		assertThat(result).isEmpty();
	}

	@Test
	void collectHeadersMixedCase() {
		ServerRequest request = mock(ServerRequest.class);
		ServerRequest.Headers headers = mock(ServerRequest.Headers.class);
		HttpHeaders httpHeaders = new HttpHeaders();
		httpHeaders.addAll("X-Custom", List.of("one", "two"));
		httpHeaders.add("x-custom", "three");

		when(request.headers()).thenReturn(headers);
		when(headers.asHttpHeaders()).thenReturn(httpHeaders);

		Map<String, List<String>> result = HeaderUtils.collectHeaders(request);

		assertThat(result).hasSize(1);
		assertThat(result).containsKey("x-custom");
		assertThat(result.get("x-custom")).containsExactlyInAnyOrder("one", "two", "three");
	}

}
