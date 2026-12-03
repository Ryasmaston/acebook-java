package com.makersacademy.acebook.controller.likes;

import com.makersacademy.acebook.model.Post;
import com.makersacademy.acebook.model.User;
import com.makersacademy.acebook.model.like.PostLike;
import com.makersacademy.acebook.model.like.ReactionType;
import com.makersacademy.acebook.repository.PostRepository;
import com.makersacademy.acebook.repository.UserRepository;
import com.makersacademy.acebook.repository.like.PostLikeRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.view.RedirectView;

import java.util.Optional;

@Controller
public class PostLikesController {

    @Autowired
    PostLikeRepository postLikeRepository;

    @Autowired
    PostRepository postRepository;

    @Autowired
    UserRepository userRepository;

    @PostMapping("/posts/{id}/like")
    public Object toggleLike(@PathVariable Long id,
                             @RequestParam ReactionType reaction,
                             @RequestHeader(value = "HX-Request", required = false) String hxRequest,
                             @RequestHeader(value = "Referer", required = false) String referer,
                             Model model) {
        DefaultOidcUser principal = (DefaultOidcUser) SecurityContextHolder
                .getContext()
                .getAuthentication()
                .getPrincipal();

        String userEmail = (String) principal.getAttributes().get("email");

        User loggedInUser = userRepository
                .findUserByEmail(userEmail)
                .orElseThrow(() -> new IllegalStateException(
                        "Operation failed - try again later"
                ));

        Post targetPost = postRepository
                .findById(id)
                .orElseThrow(() -> new IllegalStateException(
                        "No post found"
                ));

        Optional<PostLike> existingLike = postLikeRepository
                .findByUserAndPost(loggedInUser, targetPost);

        if (existingLike.isPresent()) {
            PostLike like = existingLike.get();
            if (like.getReaction() == reaction) {
                postLikeRepository.delete(like);
            } else {
                like.setReaction(reaction);
                postLikeRepository.save(like);
            }
        } else {
            postLikeRepository.save(new PostLike(loggedInUser, targetPost, reaction));
        }

        if (hxRequest != null) {
            model.addAttribute("post", targetPost);
            model.addAttribute("postLikes", postLikeRepository.findAll());
            model.addAttribute("reactionTypes", ReactionType.values());
            return "fragments/post-card :: postLikeSection";
        }

        if (referer != null) {
            String path = java.net.URI.create(referer).getPath();
            if (path != null && path.startsWith("/") && !path.startsWith("//")) {
                return new RedirectView(path);
            }
        }
        return new RedirectView("/posts");
    }
}
