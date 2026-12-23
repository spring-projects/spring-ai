/*
 * Copyright and licensing information for this source code can be found in
 * the NOTICE and LICENSE files distributed with this project.
 */

package org.springframework.ai.vectorstore;

public final class SpringAIVectorStoreTypes {

	private SpringAIVectorStoreTypes() {
		// Avoids instantiation
	}

	public static final String VECTOR_STORE_PREFIX = "spring.ai.vectorstore";

	public static final String TYPE = VECTOR_STORE_PREFIX + ".type";

	public static final String AZURE = "azure";

	public static final String CASSANDRA = "cassandra";

	public static final String CHROMA = "chroma";

	public static final String ELASTICSEARCH = "elasticsearch";

	public static final String GEMFIRE = "gemfire";

	public static final String MARIADB = "mariadb";

	public static final String MILVUS = "milvus";

	public static final String MONGODB_ATLAS = "mongodb-atlas";

	public static final String NEO4J = "neo4j";

	public static final String OPENSEARCH = "opensearch";

	public static final String ORACLE = "oracle";

	public static final String PGVECTOR = "pgvector";

	public static final String PINECONE = "pinecone";

	public static final String QDRANT = "qdrant";

	public static final String REDIS = "redis";

	public static final String TYPESENSE = "typesense";

	public static final String WEAVIATE = "weaviate";

	public static final String BEDROCK_KNOWLEDGE_BASE = "bedrock-knowledge-base";

	public static final String S3 = "S3";

}
