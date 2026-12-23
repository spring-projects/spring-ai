/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore.pgvector;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.only;
import static org.mockito.Mockito.verify;

/**
 * @author Christian Tzolov
 */
@ExtendWith(MockitoExtension.class)
public class PgVectorEmbeddingDimensionsTests {

	@Mock
	private EmbeddingModel embeddingModel;

	@Mock
	private JdbcTemplate jdbcTemplate;

	@Test
	public void explicitlySetDimensions() {

		final int explicitDimensions = 696;

		PgVectorStore pgVectorStore = PgVectorStore.builder(this.jdbcTemplate, this.embeddingModel)
			.dimensions(explicitDimensions)
			.build();
		var dim = pgVectorStore.embeddingDimensions();

		assertThat(dim).isEqualTo(explicitDimensions);
		verify(this.embeddingModel, never()).dimensions();
	}

	@Test
	public void embeddingModelDimensions() {
		int expectedDimensions = 969;
		given(this.embeddingModel.dimensions()).willReturn(expectedDimensions);

		PgVectorStore pgVectorStore = PgVectorStore.builder(this.jdbcTemplate, this.embeddingModel).build();
		int actualDimensions = pgVectorStore.embeddingDimensions();

		assertThat(actualDimensions).isEqualTo(expectedDimensions);
		verify(this.embeddingModel, only()).dimensions();
	}

	@Test
	public void fallBackToDefaultDimensions() {
		given(this.embeddingModel.dimensions()).willThrow(new RuntimeException("Embedding model error"));

		PgVectorStore pgVectorStore = PgVectorStore.builder(this.jdbcTemplate, this.embeddingModel).build();
		int actualDimensions = pgVectorStore.embeddingDimensions();

		assertThat(actualDimensions).isEqualTo(PgVectorStore.OPENAI_EMBEDDING_DIMENSION_SIZE);
		verify(this.embeddingModel, only()).dimensions();
	}

	@Test
	public void embeddingModelReturnsZeroDimensions() {
		given(this.embeddingModel.dimensions()).willReturn(0);

		PgVectorStore pgVectorStore = PgVectorStore.builder(this.jdbcTemplate, this.embeddingModel).build();
		int actualDimensions = pgVectorStore.embeddingDimensions();

		assertThat(actualDimensions).isEqualTo(PgVectorStore.OPENAI_EMBEDDING_DIMENSION_SIZE);
		verify(this.embeddingModel, only()).dimensions();
	}

	@Test
	public void embeddingModelReturnsNegativeDimensions() {
		given(this.embeddingModel.dimensions()).willReturn(-5);

		PgVectorStore pgVectorStore = PgVectorStore.builder(this.jdbcTemplate, this.embeddingModel).build();
		int actualDimensions = pgVectorStore.embeddingDimensions();

		assertThat(actualDimensions).isEqualTo(PgVectorStore.OPENAI_EMBEDDING_DIMENSION_SIZE);
		verify(this.embeddingModel, only()).dimensions();
	}

	@Test
	public void explicitZeroDimensionsUsesEmbeddingModel() {
		int embeddingModelDimensions = 768;
		given(this.embeddingModel.dimensions()).willReturn(embeddingModelDimensions);

		PgVectorStore pgVectorStore = PgVectorStore.builder(this.jdbcTemplate, this.embeddingModel)
			.dimensions(0)
			.build();
		int actualDimensions = pgVectorStore.embeddingDimensions();

		assertThat(actualDimensions).isEqualTo(embeddingModelDimensions);
		verify(this.embeddingModel, only()).dimensions();
	}

	@Test
	public void explicitNegativeDimensionsUsesEmbeddingModel() {
		int embeddingModelDimensions = 512;
		given(this.embeddingModel.dimensions()).willReturn(embeddingModelDimensions);

		PgVectorStore pgVectorStore = PgVectorStore.builder(this.jdbcTemplate, this.embeddingModel)
			.dimensions(-1)
			.build();
		int actualDimensions = pgVectorStore.embeddingDimensions();

		assertThat(actualDimensions).isEqualTo(embeddingModelDimensions);
		verify(this.embeddingModel, only()).dimensions();
	}

}
