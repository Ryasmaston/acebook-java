package com.makersacademy.acebook.model;

import static org.hamcrest.CoreMatchers.nullValue;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.core.IsEqual.equalTo;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import org.junit.jupiter.api.Test;

public class FriendshipTest {

    private User requester = new User("a@email.com");
    private User addressee = new User("b@email.com");
    private Friendship friendship = new Friendship(requester, addressee);

    @Test
    public void friendshipHasRequesterAndAddressee() {
        assertThat(friendship.getRequester(), equalTo(requester));
        assertThat(friendship.getAddressee(), equalTo(addressee));
    }

    @Test
    public void newFriendshipIsPending() {
        assertThat(friendship.getStatus(), equalTo(Friendship.Status.PENDING));
    }

    @Test
    public void newFriendshipHasNoId() {
        assertThat(friendship.getId(), nullValue());
    }

    @Test
    public void friendshipCanBeAccepted() {
        friendship.setStatus(Friendship.Status.ACCEPTED);
        assertThat(friendship.getStatus(), equalTo(Friendship.Status.ACCEPTED));
    }

    @Test
    public void defaultConstructorLeavesFieldsUnset() {
        Friendship f = new Friendship();
        assertThat(f.getRequester(), nullValue());
        assertThat(f.getAddressee(), nullValue());
        assertThat(f.getStatus(), nullValue());
    }

    @Test
    public void toStringAndHashCodeDoNotThrow() {
        assertDoesNotThrow(friendship::toString);
        assertDoesNotThrow(friendship::hashCode);
    }
}