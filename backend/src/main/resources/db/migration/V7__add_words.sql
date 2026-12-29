
ALTER vector_store ADD_COLUMN words tsvector GENERATED ALWAYS AS (to_tsvector('english', content)) STORED;

CREATE INDEX vector_store_words_idx ON vectore_store USING gin (words);