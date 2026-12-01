ALTER TABLE post_likes
    ADD COLUMN reaction text NOT NULL DEFAULT 'LIKE',
    ADD CONSTRAINT post_likes_reaction_check
        CHECK (reaction IN ('LIKE', 'LOVE', 'CARE', 'HAHA', 'WOW', 'SAD', 'ANGRY'));