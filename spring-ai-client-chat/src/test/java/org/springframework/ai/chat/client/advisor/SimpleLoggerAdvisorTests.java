/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.chat.client.advisor;

import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Flux;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.when;

/**
 * @author Christian Tzolov
 * @author Sebastien Deleuze
 */
@ExtendWith({ MockitoExtension.class, OutputCaptureExtension.class })
@ActiveProfiles("logging-test")
public class SimpleLoggerAdvisorTests {

	@Mock
	ChatModel chatModel;

	@Captor
	ArgumentCaptor<Prompt> promptCaptor;

	@Test
	public void callLogging(CapturedOutput output) {

		given(this.chatModel.call(this.promptCaptor.capture()))
			.willReturn(new ChatResponse(List.of(new Generation(new AssistantMessage("Your answer is ZXY")))));
		when(this.chatModel.getOptions()).thenReturn(ChatOptions.builder().build());

		var loggerAdvisor = new SimpleLoggerAdvisor();

		var chatClient = ChatClient.builder(this.chatModel).defaultAdvisors(loggerAdvisor).build();

		var content = chatClient.prompt().user("Please answer my question XYZ").call().content();

		validate(content, output);
	}

	@Test
	public void streamLogging(CapturedOutput output) {

		given(this.chatModel.stream(this.promptCaptor.capture())).willReturn(Flux.generate(
				() -> new ChatResponse(List.of(new Generation(new AssistantMessage("Your answer is ZXY")))),
				(state, sink) -> {
					sink.next(state);
					sink.complete();
					return state;
				}));
		when(this.chatModel.getOptions()).thenReturn(ChatOptions.builder().build());

		var loggerAdvisor = new SimpleLoggerAdvisor();

		var chatClient = ChatClient.builder(this.chatModel).defaultAdvisors(loggerAdvisor).build();

		String content = join(chatClient.prompt().user("Please answer my question XYZ").stream().content());

		validate(content, output);
	}

	@Test
	public void loggingOrder() {

		var loggerAdvisor = new SimpleLoggerAdvisor(1);

		assertThat(loggerAdvisor.getOrder()).isEqualTo(1);
	}

	private void validate(String content, CapturedOutput output) {
		assertThat(content).isEqualTo("Your answer is ZXY");

		UserMessage userMessage = (UserMessage) this.promptCaptor.getValue().getInstructions().get(0);
		assertThat(userMessage.getText()).isEqualToIgnoringWhitespace("Please answer my question XYZ");

		assertThat(output.getOut()).contains("request: ChatClientRequest", "Please answer my question XYZ");
		assertThat(output.getOut()).contains("response:", "finishReason");
	}

	private String join(Flux<String> fluxContent) {
		return fluxContent.collectList().block().stream().collect(Collectors.joining());
	}

}
