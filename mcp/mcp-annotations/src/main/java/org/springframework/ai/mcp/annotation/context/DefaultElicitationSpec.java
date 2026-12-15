/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.mcp.annotation.context;

import java.util.HashMap;
import java.util.Map;

import org.springframework.ai.mcp.annotation.context.McpRequestContextTypes.ElicitationSpec;

public class DefaultElicitationSpec implements ElicitationSpec {

	protected String message;

	protected Map<String, Object> meta = new HashMap<>();

	protected String message() {
		return this.message;
	}

	protected Map<String, Object> meta() {
		return this.meta;
	}

	@Override
	public ElicitationSpec message(String message) {
		this.message = message;
		return this;
	}

	@Override
	public ElicitationSpec meta(Map<String, Object> m) {
		if (m != null) {
			this.meta.putAll(m);
		}
		return this;
	}

	@Override
	public ElicitationSpec meta(String k, Object v) {
		if (k != null && v != null) {
			this.meta.put(k, v);
		}
		return this;
	}

}
