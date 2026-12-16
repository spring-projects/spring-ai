/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.anthropic;

import org.jspecify.annotations.Nullable;

/**
 * Represents an individual web search result returned by Anthropic's built-in web search
 * tool. Accessible via {@code chatResponse.getMetadata().get("web-search-results")}.
 *
 * @param title the page title
 * @param url the source URL
 * @param pageAge how old the page is, or null if not available
 * @author Soby Chacko
 * @since 1.0.0
 */
public record AnthropicWebSearchResult(String title, String url, @Nullable String pageAge) {
}
