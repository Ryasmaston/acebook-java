CREATE TABLE comment_likes (
    id bigserial PRIMARY KEY,
    user_id bigint NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    comment_id bigint NOT NULL REFERENCES comments(id) ON DELETE CASCADE,
    reaction text NOT NULL DEFAULT 'LIKE',
    CONSTRAINT comment_likes_reaction_check
        CHECK (reaction IN ('LIKE', 'LOVE', 'CARE', 'HAHA', 'WOW', 'SAD', 'ANGRY')),
    UNIQUE (user_id, comment_id)
);