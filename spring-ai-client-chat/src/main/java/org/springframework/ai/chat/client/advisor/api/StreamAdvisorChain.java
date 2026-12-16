/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.client.advisor.api;

import java.util.List;

import reactor.core.publisher.Flux;

import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;

/**
 * A chain of {@link StreamAdvisor} instances orchestrating the execution of a
 * {@link ChatClientRequest} on the next {@link StreamAdvisor} in the chain.
 *
 * @author Christian Tzolov
 * @author Dariusz Jedrzejczyk
 * @author Thomas Vitale
 * @since 1.0.0
 */
public interface StreamAdvisorChain extends AdvisorChain {

	/**
	 * Invokes the next {@link StreamAdvisor} in the {@link StreamAdvisorChain} with the
	 * given request.
	 */
	Flux<ChatClientResponse> nextStream(ChatClientRequest chatClientRequest);

	/**
	 * Returns the list of all the {@link StreamAdvisor} instances included in this chain
	 * at the time of its creation.
	 */
	List<StreamAdvisor> getStreamAdvisors();

	/**
	 * Creates a new StreamAdvisorChain copy that contains all advisors after the
	 * specified advisor.
	 * @param after the StreamAdvisor after which to copy the chain
	 * @return a new StreamAdvisorChain containing all advisors after the specified
	 * advisor
	 * @throws IllegalArgumentException if the specified advisor is not part of the chain
	 */
	StreamAdvisorChain copy(StreamAdvisor after);

}
