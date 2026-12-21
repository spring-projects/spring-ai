/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.openai.setup;

import com.azure.core.credential.TokenCredential;
import com.openai.credential.Credential;

import org.springframework.util.Assert;

/**
 * Factory for adapting Azure credentials for use with OpenAI models hosted on Microsoft
 * Foundry.
 *
 * @author c.kai
 * @since 2.0.2
 */
public final class AzureOpenAiCredentials {

	private AzureOpenAiCredentials() {
	}

	/**
	 * Adapt an Azure {@link TokenCredential} to an OpenAI {@link Credential}.
	 * @param tokenCredential the Azure credential to adapt
	 * @return an OpenAI credential configured for Microsoft Foundry
	 */
	public static Credential from(TokenCredential tokenCredential) {
		Assert.notNull(tokenCredential, "tokenCredential must not be null");
		return AzureInternalOpenAiHelper.getAzureCredential(tokenCredential);
	}

}
