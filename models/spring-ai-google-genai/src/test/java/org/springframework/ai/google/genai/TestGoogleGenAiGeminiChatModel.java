/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.google.genai;

import com.google.genai.Client;
import com.google.genai.types.GenerateContentResponse;

import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.core.retry.RetryTemplate;

/**
 * @author Mark Pollack
 */
public class TestGoogleGenAiGeminiChatModel extends GoogleGenAiChatModel {

	private GenerateContentResponse mockGenerateContentResponse;

	public TestGoogleGenAiGeminiChatModel(Client genAiClient, GoogleGenAiChatOptions options,
			RetryTemplate retryTemplate) {
		super(genAiClient, options, ToolCallingManager.builder().build(), retryTemplate, null);
	}

	@Override
	GenerateContentResponse getContentResponse(GeminiRequest request) {
		if (this.mockGenerateContentResponse != null) {
			return this.mockGenerateContentResponse;
		}
		return super.getContentResponse(request);
	}

	public void setMockGenerateContentResponse(GenerateContentResponse mockGenerateContentResponse) {
		this.mockGenerateContentResponse = mockGenerateContentResponse;
	}

}
