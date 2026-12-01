package com.makersacademy.acebook.model.like;

import lombok.Getter;

@Getter
public enum ReactionType {
    LIKE("Like", "👍"),
    LOVE("Love", "❤️"),
    CARE("Care", "🤗"),
    HAHA("Haha", "😂"),
    WOW("Wow", "😮"),
    SAD("Sad", "😢"),
    ANGRY("Angry", "😡");

    private final String label;
    private final String emoji;

    ReactionType(String label, String emoji) {
        this.label = label;
        this.emoji = emoji;
    }
}
