package com.makersacademy.acebook.model.like;

import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.CoreMatchers.notNullValue;
import static org.hamcrest.MatcherAssert.assertThat;

import org.junit.jupiter.api.Test;

public class ReactionTypeTest {

    @Test
    public void hasSevenReactions() {
        assertThat(ReactionType.values().length, equalTo(7));
    }

    @Test
    public void likeIsFirstInTheMenu() {
        assertThat(ReactionType.values()[0], equalTo(ReactionType.LIKE));
    }

    @Test
    public void angryIsLastInTheMenu() {
        assertThat(ReactionType.values()[6], equalTo(ReactionType.ANGRY));
    }

    @Test
    public void eachReactionHasAnEmojiAndLabel() {
        for (ReactionType type : ReactionType.values()) {
            assertThat(type.getEmoji(), notNullValue());
            assertThat(type.getLabel(), notNullValue());
        }
    }
}
