package com.makersacademy.acebook.controller.likes;

import com.makersacademy.acebook.model.Comment;
import com.makersacademy.acebook.model.User;
import com.makersacademy.acebook.model.like.CommentLike;
import com.makersacademy.acebook.model.like.ReactionType;
import com.makersacademy.acebook.repository.CommentRepository;
import com.makersacademy.acebook.repository.UserRepository;
import com.makersacademy.acebook.repository.like.CommentLikeRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.view.RedirectView;

import java.util.Optional;

@Controller
public class CommentLikesController {

    @Autowired
    CommentLikeRepository commentLikeRepository;

    @Autowired
    CommentRepository commentRepository;

    @Autowired
    UserRepository userRepository;

    @PostMapping("/comments/{id}/like")
    public RedirectView react(@PathVariable Long id, @RequestParam ReactionType reaction) {
        DefaultOidcUser principal = (DefaultOidcUser) SecurityContextHolder
                .getContext()
                .getAuthentication()
                .getPrincipal();

        String userEmail = (String) principal.getAttributes().get("email");

        User loggedInUser = userRepository
                .findUserByUsername(userEmail)
                .orElseThrow(() -> new IllegalStateException(
                        "Operation failed - try again later"
                ));

        Comment targetComment = commentRepository
                .findById(id)
                .orElseThrow(() -> new IllegalStateException(
                        "No comment found"
                ));

        Optional<CommentLike> existingLike = commentLikeRepository
                .findByUserAndComment(loggedInUser, targetComment);

        if (existingLike.isPresent()) {
            CommentLike like = existingLike.get();
            if (like.getReaction() == reaction) {
                commentLikeRepository.delete(like);
            } else {
                like.setReaction(reaction);
                commentLikeRepository.save(like);
            }
        } else {
            commentLikeRepository.save(new CommentLike(loggedInUser, targetComment, reaction));
        }

        return new RedirectView("/posts");
    }

    @PostMapping("/profile/comments/{id}/like")
    public RedirectView reactProfile(@PathVariable Long id, @RequestParam ReactionType reaction) {
        DefaultOidcUser principal = (DefaultOidcUser) SecurityContextHolder
                .getContext()
                .getAuthentication()
                .getPrincipal();

        String userEmail = (String) principal.getAttributes().get("email");

        User loggedInUser = userRepository
                .findUserByUsername(userEmail)
                .orElseThrow(() -> new IllegalStateException(
                        "Operation failed - try again later"
                ));

        Comment targetComment = commentRepository
                .findById(id)
                .orElseThrow(() -> new IllegalStateException(
                        "No comment found"
                ));

        Optional<CommentLike> existingLike = commentLikeRepository
                .findByUserAndComment(loggedInUser, targetComment);

        if (existingLike.isPresent()) {
            CommentLike like = existingLike.get();
            if (like.getReaction() == reaction) {
                commentLikeRepository.delete(like);
            } else {
                like.setReaction(reaction);
                commentLikeRepository.save(like);
            }
        } else {
            commentLikeRepository.save(new CommentLike(loggedInUser, targetComment, reaction));
        }

        return new RedirectView("/profile");
    }
}
