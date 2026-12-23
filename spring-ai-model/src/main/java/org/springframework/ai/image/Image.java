/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.image;

import java.util.Objects;

import org.jspecify.annotations.Nullable;

public class Image {

	/**
	 * The URL where the image can be accessed.
	 */
	private @Nullable String url;

	/**
	 * Base64 encoded image string.
	 */
	private @Nullable String b64Json;

	public Image(@Nullable String url, @Nullable String b64Json) {
		this.url = url;
		this.b64Json = b64Json;
	}

	public @Nullable String getUrl() {
		return this.url;
	}

	public void setUrl(String url) {
		this.url = url;
	}

	public @Nullable String getB64Json() {
		return this.b64Json;
	}

	public void setB64Json(String b64Json) {
		this.b64Json = b64Json;
	}

	@Override
	public String toString() {
		return "Image{" + "url='" + this.url + '\'' + ", b64Json='" + this.b64Json + '\'' + '}';
	}

	@Override
	public boolean equals(@Nullable Object o) {
		if (this == o) {
			return true;
		}
		if (!(o instanceof Image image)) {
			return false;
		}
		return Objects.equals(this.url, image.url) && Objects.equals(this.b64Json, image.b64Json);
	}

	@Override
	public int hashCode() {
		return Objects.hash(this.url, this.b64Json);
	}

}
