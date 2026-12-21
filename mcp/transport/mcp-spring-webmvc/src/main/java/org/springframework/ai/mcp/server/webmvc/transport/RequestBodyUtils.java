/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.server.webmvc.transport;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.OptionalLong;

import org.springframework.http.MediaType;
import org.springframework.web.server.ContentTooLargeException;
import org.springframework.web.servlet.function.ServerRequest;

/**
 * Utility class for reading HTTP request bodies. Internal use only.
 *
 * @author Daniel Garnier-Moiroux
 */
final class RequestBodyUtils {

	/**
	 * Default maximum size of a single request body: 16 MiB. Matches the default of the
	 * MCP Java SDK servlet transports.
	 */
	static final int DEFAULT_MAX_REQUEST_SIZE = 16 * 1024 * 1024;

	private RequestBodyUtils() {
	}

	/**
	 * Reads the request body as a String, reading at most {@code maxSize} bytes.
	 * <p>
	 * {@code ServerRequest#body(String.class)} buffers the whole body with no limit, and
	 * servlet containers do not bound non-form bodies either, so a client streaming a
	 * chunked request with no {@code Content-Length} could exhaust the heap. Reading
	 * stops as soon as the body is known to exceed {@code maxSize}, so memory use stays
	 * bounded by that size.
	 * <p>
	 * The body is decoded with the charset of the {@code Content-Type} header, or UTF-8
	 * when none is given, which is the JSON default (RFC 8259).
	 * @param request the incoming request
	 * @param maxSize the maximum number of bytes accepted
	 * @return the decoded request body
	 * @throws ContentTooLargeException if the body is larger than {@code maxSize}
	 * @throws IOException if reading the body fails
	 */
	static String readBody(ServerRequest request, int maxSize) throws IOException {
		OptionalLong contentLength = request.headers().contentLength();
		if (contentLength.isPresent() && contentLength.getAsLong() > maxSize) {
			throw new ContentTooLargeException(null);
		}
		// Read one byte past the limit to detect bodies that exceed it. readNBytes
		// allocates incrementally, so memory is proportional to the bytes actually read.
		int readLimit = (int) Math.min((long) maxSize + 1, Integer.MAX_VALUE);
		byte[] bytes = request.servletRequest().getInputStream().readNBytes(readLimit);
		if (bytes.length > maxSize) {
			throw new ContentTooLargeException(null);
		}
		Charset charset = request.headers().contentType().map(MediaType::getCharset).orElse(StandardCharsets.UTF_8);
		return new String(bytes, charset);
	}

}
