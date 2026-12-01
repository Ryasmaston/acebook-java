package com.makersacademy.acebook.model.like;

import com.makersacademy.acebook.model.Comment;
import com.makersacademy.acebook.model.User;
import jakarta.persistence.*;
import lombok.Data;

@Data
@Entity
@Table(name = "COMMENT_LIKES")
public class CommentLike {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne
    @JoinColumn(name = "comment_id", nullable = false)
    private Comment comment;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ReactionType reaction;

    public CommentLike() {}

    public CommentLike(User user, Comment comment, ReactionType reaction) {
        this.user = user;
        this.comment = comment;
        this.reaction = reaction;
    }
}
