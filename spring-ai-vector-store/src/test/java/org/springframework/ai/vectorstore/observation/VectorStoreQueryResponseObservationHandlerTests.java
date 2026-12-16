/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.observation;

import java.util.List;

import io.micrometer.observation.Observation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.springframework.ai.document.Document;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link VectorStoreQueryResponseObservationHandler}.
 *
 * @author Christian Tzolov
 * @author Thomas Vitale
 * @author Jonatan Ivanov
 */
@ExtendWith(OutputCaptureExtension.class)
class VectorStoreQueryResponseObservationHandlerTests {

	private final VectorStoreQueryResponseObservationHandler observationHandler = new VectorStoreQueryResponseObservationHandler();

	@Test
	void whenNotSupportedObservationContextThenReturnFalse() {
		var context = new Observation.Context();
		assertThat(this.observationHandler.supportsContext(context)).isFalse();
	}

	@Test
	void whenSupportedObservationContextThenReturnTrue() {
		var context = VectorStoreObservationContext.builder("db", VectorStoreObservationContext.Operation.ADD).build();
		assertThat(this.observationHandler.supportsContext(context)).isTrue();
	}

	@Test
	void whenEmptyQueryResponseThenOutputNothing(CapturedOutput output) {
		var context = VectorStoreObservationContext.builder("db", VectorStoreObservationContext.Operation.ADD).build();
		this.observationHandler.onStop(context);
		assertThat(output).containsIgnoringNewLines("""
				INFO  o.s.a.v.o.VectorStoreQueryResponseObservationHandler -- Vector Store Query Response:
				[]
				""");
	}

	@Test
	void whenNonEmptyQueryResponseThenOutputIt(CapturedOutput output) {
		var context = VectorStoreObservationContext.builder("db", VectorStoreObservationContext.Operation.ADD).build();
		context.setQueryResponse(List.of(new Document("doc1"), new Document("doc2")));
		this.observationHandler.onStop(context);
		assertThat(output).containsIgnoringNewLines("""
				INFO  o.s.a.v.o.VectorStoreQueryResponseObservationHandler -- Vector Store Query Response:
				["doc1", "doc2"]
				""");
	}

}
