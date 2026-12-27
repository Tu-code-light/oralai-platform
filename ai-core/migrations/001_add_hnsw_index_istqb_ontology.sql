-- W2-M3-01: Create HNSW index for fast Cosine Similarity retrieval on istqb_ontology
-- Requires pgvector >= 0.5.0

CREATE EXTENSION IF NOT EXISTS vector;

-- HNSW index using cosine distance operator (<=>) via vector_cosine_ops.
-- Parameters:
--   m = 16: max bidirectional links per node (good recall/memory balance for 1024-dim bge-m3)
--   ef_construction = 64: dynamic candidate list size during index build
CREATE INDEX IF NOT EXISTS idx_istqb_ontology_embedding_hnsw
    ON istqb_ontology
    USING hnsw (embedding vector_cosine_ops)
    WITH (m = 16, ef_construction = 64);
