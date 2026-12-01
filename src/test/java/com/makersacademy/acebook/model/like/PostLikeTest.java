package com.makersacademy.acebook.model.like;

import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.CoreMatchers.nullValue;
import static org.hamcrest.CoreMatchers.sameInstance;
import static org.hamcrest.MatcherAssert.assertThat;

import com.makersacademy.acebook.model.Post;
import com.makersacademy.acebook.model.User;
import org.junit.jupiter.api.Test;

public class PostLikeTest {

    private final PostLike postLike = new PostLike();

    @Test
    public void postLikeStartsWithNoUser() {
        assertThat(postLike.getUser(), nullValue());
    }

    @Test
    public void postLikeStartsWithNoPost() {
        assertThat(postLike.getPost(), nullValue());
    }

    @Test
    public void postLikeStartsWithNoReaction() { assertThat(postLike.getReaction(), nullValue()); }

    @Test
    public void postLikeCanBeLinkedToUser() {
        User user = new User("test@email.com", true);
        postLike.setUser(user);
        assertThat(postLike.getUser(), equalTo(user));
    }

    @Test
    public void postLikeCanBeLinkedToPost() {
        Post post = new Post("hello", "Test title", null);
        postLike.setPost(post);
        assertThat(postLike.getPost(), equalTo(post));
    }

    @Test
    public void reactionCanBeChanged() {
        postLike.setReaction(ReactionType.LOVE);
        assertThat(postLike.getReaction(), sameInstance(ReactionType.LOVE));
    }

    @Test
    public void constructorStoresUserAndPostAndReaction() {
        User user = new User("test@email.com", true);
        Post post = new Post("hello", "Test title", null);
        PostLike like = new PostLike(user, post, ReactionType.LIKE);
        assertThat(like.getUser(), sameInstance(user));
        assertThat(like.getPost(), sameInstance(post));
        assertThat(like.getReaction(), sameInstance(ReactionType.LIKE));
    }
}