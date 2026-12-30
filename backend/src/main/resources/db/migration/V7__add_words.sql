
ALTER TABLE vector_store ADD COLUMN words tsvector GENERATED ALWAYS AS (to_tsvector('english', content)) STORED;

CREATE INDEX vector_store_words_idx ON vector_store USING gin (words);