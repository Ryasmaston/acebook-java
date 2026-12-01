CREATE TABLE messages (id BIGSERIAL PRIMARY KEY,
                        sender_id BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
                        recipient_id BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
                        content VARCHAR(1000) NOT NULL,
                        sent_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX messages_conversation_idx ON messages (sender_id, recipient_id, id);