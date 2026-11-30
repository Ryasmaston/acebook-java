CREATE TABLE friendships (id BIGSERIAL PRIMARY KEY,
                            requester_id BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
                            addressee_id BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
                            status VARCHAR(20) NOT NULL CHECK (status IN ('PENDING', 'ACCEPTED')),
                            CHECK (requester_id <> addressee_id)
);

CREATE UNIQUE INDEX friendships_pair_idx
    ON friendships (LEAST(requester_id, addressee_id), GREATEST(requester_id, addressee_id));