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

package org.springframework.ai.mcp.server.webmvc.transport;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import org.junit.jupiter.api.Test;

import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ContentTooLargeException;
import org.springframework.web.servlet.function.ServerRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class RequestBodyUtilsTests {

	@Test
	void readsBodyWithinLimit() throws IOException {
		MockHttpServletRequest servletRequest = new MockHttpServletRequest("POST", "/mcp");
		servletRequest.setContent("{\"jsonrpc\":\"2.0\"}".getBytes(StandardCharsets.UTF_8));

		String body = RequestBodyUtils.readBody(serverRequest(servletRequest), 1024);

		assertThat(body).isEqualTo("{\"jsonrpc\":\"2.0\"}");
	}

	@Test
	void readsBodyOfExactlyMaxSize() throws IOException {
		MockHttpServletRequest servletRequest = new MockHttpServletRequest("POST", "/mcp");
		servletRequest.setContent("a".repeat(16).getBytes(StandardCharsets.UTF_8));

		String body = RequestBodyUtils.readBody(serverRequest(servletRequest), 16);

		assertThat(body).hasSize(16);
	}

	@Test
	void rejectsDeclaredContentLengthAboveLimitWithoutReading() {
		TrackingRequest servletRequest = new TrackingRequest(new byte[0], false);
		servletRequest.addHeader(HttpHeaders.CONTENT_LENGTH, "17");

		assertThatExceptionOfType(ContentTooLargeException.class)
			.isThrownBy(() -> RequestBodyUtils.readBody(serverRequest(servletRequest), 16));
		assertThat(servletRequest.inputStreamRequested).isFalse();
	}

	@Test
	void rejectsChunkedBodyAboveLimit() {
		// No Content-Length: the limit must be enforced while reading.
		TrackingRequest servletRequest = new TrackingRequest(new byte[1024], true);

		assertThatExceptionOfType(ContentTooLargeException.class)
			.isThrownBy(() -> RequestBodyUtils.readBody(serverRequest(servletRequest), 16));
		assertThat(servletRequest.bytesRead).isEqualTo(17);
	}

	@Test
	void decodesWithContentTypeCharset() throws IOException {
		MockHttpServletRequest servletRequest = new MockHttpServletRequest("POST", "/mcp");
		servletRequest.setContentType("application/json;charset=ISO-8859-1");
		servletRequest.setContent("\"é\"".getBytes(StandardCharsets.ISO_8859_1));

		String body = RequestBodyUtils.readBody(serverRequest(servletRequest), 1024);

		assertThat(body).isEqualTo("\"é\"");
	}

	@Test
	void decodesAsUtf8ByDefault() throws IOException {
		MockHttpServletRequest servletRequest = new MockHttpServletRequest("POST", "/mcp");
		servletRequest.setContentType("application/json");
		servletRequest.setContent("\"é\"".getBytes(StandardCharsets.UTF_8));

		String body = RequestBodyUtils.readBody(serverRequest(servletRequest), 1024);

		assertThat(body).isEqualTo("\"é\"");
	}

	private static ServerRequest serverRequest(MockHttpServletRequest servletRequest) {
		return ServerRequest.create(servletRequest, List.of());
	}

	/**
	 * Request that records how much of its body is consumed, and can hide its length to
	 * behave like a chunked request.
	 */
	private static final class TrackingRequest extends MockHttpServletRequest {

		private final ByteArrayInputStream content;

		private final boolean chunked;

		private boolean inputStreamRequested;

		private int bytesRead;

		TrackingRequest(byte[] content, boolean chunked) {
			super("POST", "/mcp");
			this.content = new ByteArrayInputStream(content);
			this.chunked = chunked;
		}

		@Override
		public int getContentLength() {
			return this.chunked ? -1 : super.getContentLength();
		}

		@Override
		public long getContentLengthLong() {
			return this.chunked ? -1 : super.getContentLengthLong();
		}

		@Override
		public ServletInputStream getInputStream() {
			this.inputStreamRequested = true;
			return new ServletInputStream() {

				@Override
				public int read() {
					int b = TrackingRequest.this.content.read();
					if (b != -1) {
						TrackingRequest.this.bytesRead++;
					}
					return b;
				}

				@Override
				public int read(byte[] b, int off, int len) {
					int n = TrackingRequest.this.content.read(b, off, len);
					if (n > 0) {
						TrackingRequest.this.bytesRead += n;
					}
					return n;
				}

				@Override
				public boolean isFinished() {
					return TrackingRequest.this.content.available() == 0;
				}

				@Override
				public boolean isReady() {
					return true;
				}

				@Override
				public void setReadListener(ReadListener readListener) {
					throw new UnsupportedOperationException();
				}

			};
		}

	}

}
