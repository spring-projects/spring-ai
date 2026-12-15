/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.client.advisor.api;

import java.util.List;

import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;

/**
 * A chain of {@link CallAdvisor} instances orchestrating the execution of a
 * {@link ChatClientRequest} on the next {@link CallAdvisor} in the chain.
 *
 * @author Christian Tzolov
 * @author Dariusz Jedrzejczyk
 * @author Thomas Vitale
 * @since 1.0.0
 */
public interface CallAdvisorChain extends AdvisorChain {

	/**
	 * Invokes the next {@link CallAdvisor} in the {@link CallAdvisorChain} with the given
	 * request.
	 */
	ChatClientResponse nextCall(ChatClientRequest chatClientRequest);

	/**
	 * Returns the list of all the {@link CallAdvisor} instances included in this chain at
	 * the time of its creation.
	 */
	List<CallAdvisor> getCallAdvisors();

	/**
	 * Creates a new CallAdvisorChain copy that contains all advisors after the specified
	 * advisor.
	 * @param after the CallAdvisor after which to copy the chain
	 * @return a new CallAdvisorChain containing all advisors after the specified advisor
	 * @throws IllegalArgumentException if the specified advisor is not part of the chain
	 */
	CallAdvisorChain copy(CallAdvisor after);

}
