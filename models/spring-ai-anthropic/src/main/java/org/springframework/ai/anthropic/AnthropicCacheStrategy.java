/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.anthropic;

/**
 * Defines the caching strategy for Anthropic prompt caching. Anthropic allows up to 4
 * cache breakpoints per request, and the cache hierarchy follows the order: tools ->
 * system -> messages.
 *
 * @author Mark Pollack
 * @author Soby Chacko
 * @since 1.1.0
 */
public enum AnthropicCacheStrategy {

	/**
	 * No caching (default behavior). All content is processed fresh on each request.
	 */
	NONE,

	/**
	 * Cache tool definitions only. Places a cache breakpoint on the last tool, while
	 * system messages and conversation history remain uncached.
	 */
	TOOLS_ONLY,

	/**
	 * Cache system instructions only. Places a cache breakpoint on the system message
	 * content. Tools are cached implicitly via Anthropic's automatic lookback mechanism.
	 */
	SYSTEM_ONLY,

	/**
	 * Cache system instructions and tool definitions. Places cache breakpoints on the
	 * last tool (breakpoint 1) and system message content (breakpoint 2).
	 */
	SYSTEM_AND_TOOLS,

	/**
	 * Cache the entire conversation history up to (but not including) the current user
	 * question. Places a cache breakpoint on the last user message in the conversation
	 * history, enabling incremental caching as the conversation grows.
	 */
	CONVERSATION_HISTORY

}
