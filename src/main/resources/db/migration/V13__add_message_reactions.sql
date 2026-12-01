ALTER TABLE messages ADD COLUMN read_at TIMESTAMPTZ;

CREATE TABLE message_reactions (message_id BIGINT NOT NULL REFERENCES messages (id) ON DELETE CASCADE,
                                user_id BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
                                emoji VARCHAR(32) NOT NULL,
                                PRIMARY KEY (message_id, user_id)
);