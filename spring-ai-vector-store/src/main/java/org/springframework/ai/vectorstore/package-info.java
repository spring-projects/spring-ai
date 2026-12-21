/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

/**
 * Provides interfaces and implementations for working with vector databases in Spring AI.
 * <p>
 * Vector databases store embeddings (numerical vector representations) of data along with
 * the original content and metadata, enabling similarity search operations. This package
 * contains two primary interfaces:
 * <ul>
 * <li>{@link org.springframework.ai.vectorstore.VectorStoreRetriever} - A read-only
 * functional interface that provides similarity search capabilities for retrieving
 * documents from a vector store. This interface follows the principle of least privilege
 * by exposing only retrieval operations.</li>
 * <li>{@link org.springframework.ai.vectorstore.VectorStore} - Extends
 * VectorStoreRetriever and adds mutation operations (add, delete) for managing documents
 * in a vector store. This interface provides complete access to vector database
 * functionality.</li>
 * </ul>
 * <p>
 * The package also includes supporting classes such as:
 * <ul>
 * <li>{@link org.springframework.ai.vectorstore.SearchRequest} - Configures similarity
 * search parameters including query text, result limits, similarity thresholds, and
 * metadata filters.</li>
 * <li>{@link org.springframework.ai.vectorstore.filter.Filter} - Provides filtering
 * capabilities for metadata-based document selection (located in the filter
 * subpackage).</li>
 * </ul>
 * <p>
 * This package is designed to support Retrieval Augmented Generation (RAG) applications
 * by providing a clean separation between read and write operations, allowing components
 * to access only the functionality they need.
 *
 * @see org.springframework.ai.vectorstore.VectorStoreRetriever
 * @see org.springframework.ai.vectorstore.VectorStore
 * @see org.springframework.ai.vectorstore.SearchRequest
 * @see org.springframework.ai.vectorstore.filter.Filter
 *
 * @author Mark Pollack
 * @since 1.0.0
 */
@NullMarked
package org.springframework.ai.vectorstore;

import org.jspecify.annotations.NullMarked;
