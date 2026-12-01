package com.makersacademy.acebook.model;

import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.CoreMatchers.notNullValue;
import static org.hamcrest.CoreMatchers.nullValue;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import org.junit.jupiter.api.Test;

import java.time.Instant;

public class MessageTest {

    private User sender = new User("a@email.com");
    private User recipient = new User("b@email.com");
    private Message message = new Message(sender, recipient, "Hello there");

    @Test
    public void messageHasSenderRecipientAndContent() {
        assertThat(message.getSender(), equalTo(sender));
        assertThat(message.getRecipient(), equalTo(recipient));
        assertThat(message.getContent(), equalTo("Hello there"));
    }

    @Test
    public void newMessageHasSentAtTime() {
        assertThat(message.getSentAt(), notNullValue());
    }

    @Test
    public void newMessageIsUnread() {
        assertThat(message.getReadAt(), nullValue());
    }

    @Test
    public void newMessageHasNoId() {
        assertThat(message.getId(), nullValue());
    }

    @Test
    public void newMessageHasNoReactions() {
        assertThat(message.getReactions().isEmpty(), equalTo(true));
    }

    @Test
    public void messageCanBeMarkedRead() {
        Instant now = Instant.now();
        message.setReadAt(now);
        assertThat(message.getReadAt(), equalTo(now));
    }

    @Test
    public void reactionsCanBeAddedAndRemoved() {
        message.getReactions().put(1L, "👍");
        assertThat(message.getReactions().get(1L), equalTo("👍"));

        message.getReactions().remove(1L);
        assertThat(message.getReactions().isEmpty(), equalTo(true));
    }

    @Test
    public void defaultConstructorLeavesFieldsUnset() {
        Message m = new Message();
        assertThat(m.getSender(), nullValue());
        assertThat(m.getRecipient(), nullValue());
        assertThat(m.getContent(), nullValue());
        assertThat(m.getSentAt(), nullValue());
        assertThat(m.getReactions(), notNullValue());
    }

    @Test
    public void toStringAndHashCodeDoNotThrow() {
        assertDoesNotThrow(message::toString);
        assertDoesNotThrow(message::hashCode);
    }
}
