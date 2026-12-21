
ALTER TABLE documents       ADD COLUMN user_id BIGINT REFERENCES users (id);
ALTER TABLE chat_sessions       ADD COLUMN user_id BIGINT REFERENCES users (id);


UPDATE documents        SET user_id = (SELECT MIN(id) FROM users);
UPDATE chat_sessions        SET user_id = (SELECT MIN(id) FROM users);


UPDATE vector_store SET metadata = metadata || jsonb_build_object('userId', (SELECT MIN(id) FROM users));


ALTER TABLE documents ALTER COLUMN user_id SET NOT NULL;
ALTER TABLE chat_sessions ALTER COLUMN user_id SET NOT NULL;


CREATE INDEX documents_user_id_idx ON documents (user_id);

CREATE INDEX chat_sessions_user_id_idx ON chat_sessions (user_id);