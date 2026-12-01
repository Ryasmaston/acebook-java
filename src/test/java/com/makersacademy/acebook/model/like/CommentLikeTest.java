package com.makersacademy.acebook.model.like;

import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.CoreMatchers.nullValue;
import static org.hamcrest.CoreMatchers.sameInstance;
import static org.hamcrest.MatcherAssert.assertThat;

import com.makersacademy.acebook.model.Comment;
import com.makersacademy.acebook.model.User;
import org.junit.jupiter.api.Test;

public class CommentLikeTest {

    private final CommentLike commentLike = new CommentLike();

    @Test
    public void commentLikeStartsWithNoUser() {
        assertThat(commentLike.getUser(), nullValue());
    }

    @Test
    public void commentLikeStartsWithNoComment() {
        assertThat(commentLike.getComment(), nullValue());
    }

    @Test
    public void commentLikeStartsWithNoReaction() {
        assertThat(commentLike.getReaction(), nullValue());
    }

    @Test
    public void commentLikeCanBeLinkedToUser() {
        User user = new User("test@email.com", true);
        commentLike.setUser(user);
        assertThat(commentLike.getUser(), equalTo(user));
    }

    @Test
    public void commentLikeCanBeLinkedToComment() {
        Comment comment = new Comment("Test Comment");
        commentLike.setComment(comment);
        assertThat(commentLike.getComment(), equalTo(comment));
    }

    @Test
    public void reactionCanBeChanged() {
        commentLike.setReaction(ReactionType.LOVE);
        assertThat(commentLike.getReaction(), sameInstance(ReactionType.LOVE));
    }

    @Test
    public void constructorStoresUserCommentAndReaction() {
        User user = new User("test@email.com", true);
        Comment comment = new Comment("Test Comment");
        CommentLike like = new CommentLike(user, comment, ReactionType.LIKE);
        assertThat(like.getUser(), sameInstance(user));
        assertThat(like.getComment(), sameInstance(comment));
        assertThat(like.getReaction(), sameInstance(ReactionType.LIKE));
    }
}