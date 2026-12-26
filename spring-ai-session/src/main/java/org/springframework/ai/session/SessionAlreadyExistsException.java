/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.session;

/**
 * Thrown by {@link SessionService#create} when a session with the requested id exists;
 * the existing session is left untouched. Two callers that create the same id
 * concurrently get one session and one of these, so the second can read what the first
 * created; {@link SessionService#findOrCreate} does.
 *
 * @author Christian Tzolov
 * @since 2.1.0
 */
public class SessionAlreadyExistsException extends IllegalStateException {

	private final String sessionId;

	public SessionAlreadyExistsException(String sessionId) {
		super("Session already exists: " + sessionId);
		this.sessionId = sessionId;
	}

	/** The id of the session that already exists. */
	public String getSessionId() {
		return this.sessionId;
	}

}
