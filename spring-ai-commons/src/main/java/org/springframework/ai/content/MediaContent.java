/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.content;

import java.util.List;

public interface MediaContent extends Content {

	/**
	 * Get the media associated with the content.
	 */
	List<Media> getMedia();

}
