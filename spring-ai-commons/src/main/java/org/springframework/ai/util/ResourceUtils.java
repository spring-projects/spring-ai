/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.springframework.core.io.DefaultResourceLoader;

/**
 * Miscellaneous Resource utility methods. Mainly for use within Spring AI
 *
 * @author Christian Tzolov
 */
public abstract class ResourceUtils {

	/**
	 * Retrieves the content of a resource as a UTF-8 encoded string.
	 *
	 * This method uses Spring's DefaultResourceLoader to load the resource from the given
	 * URI and then reads its content as a string using UTF-8 encoding. If an IOException
	 * occurs during reading, it is wrapped in a RuntimeException.
	 * @param uri The URI of the resource to be read. This can be any URI supported by
	 * Spring's ResourceLoader, such as "classpath:", "file:", or "http:".
	 * @return The content of the resource as a string.
	 * @throws RuntimeException If an error occurs while reading the resource. This
	 * exception wraps the original IOException.
	 */
	public static String getText(String uri) {
		var resource = new DefaultResourceLoader().getResource(uri);
		try {
			return resource.getContentAsString(StandardCharsets.UTF_8);
		}
		catch (IOException e) {
			throw new RuntimeException(e);
		}
	}

}
