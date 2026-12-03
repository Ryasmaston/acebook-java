package com.makersacademy.acebook.controller;

import com.makersacademy.acebook.model.Comment;
import com.makersacademy.acebook.model.Post;
import com.makersacademy.acebook.model.User;
import com.makersacademy.acebook.model.like.ReactionType;
import com.makersacademy.acebook.repository.CommentRepository;
import com.makersacademy.acebook.repository.PostRepository;
import com.makersacademy.acebook.repository.UserRepository;
import com.makersacademy.acebook.repository.like.CommentLikeRepository;
import com.makersacademy.acebook.repository.like.PostLikeRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.view.RedirectView;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
public class ProfileController {
    @Autowired
    UserRepository userRepository;

    @Autowired
    PostRepository postRepository;

    @Autowired
    CommentRepository commentRepository;

    @Autowired
    PostLikeRepository postLikeRepository;

    @Autowired
    CommentLikeRepository commentLikeRepository;

    @GetMapping("/profile")
    public String myProfile(@AuthenticationPrincipal OidcUser principal, Model model) {
        User user = userRepository.findUserByEmail(principal.getEmail())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        model.addAttribute("user", user);
        model.addAttribute("isOwnProfile", true);
        addFeed(model, user, user);
        return "profile";
    }

    @GetMapping("/profile/{id}")
    public String viewProfile(@PathVariable Long id, @AuthenticationPrincipal OidcUser principal, Model model) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        boolean isOwnProfile = principal.getEmail().equals(user.getEmail());
        User me = isOwnProfile ? user : userRepository.findUserByEmail(principal.getEmail()).orElse(null);

        model.addAttribute("user", user);
        model.addAttribute("isOwnProfile", isOwnProfile);
        addFeed(model, user, me);
        return "profile";
    }

    @PostMapping("/profile/edit")
    public RedirectView editProfile(@AuthenticationPrincipal OidcUser principal,
                                    @RequestParam String bio,
                                    @RequestParam String profilePictureUrl) {
        User user = userRepository.findUserByEmail(principal.getEmail())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        user.setBio(bio.isBlank() ? null : bio);
        user.setProfilePictureUrl(profilePictureUrl.isBlank() ? null : profilePictureUrl);
        userRepository.save(user);
        return new RedirectView("/profile");
    }

    @PostMapping("/profile/posts")
    public RedirectView addPost(@AuthenticationPrincipal OidcUser principal,
                                @RequestParam String content) {
        User user = userRepository.findUserByEmail(principal.getEmail())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        Post post = new Post();
        post.setContent(content);
        post.setUser(user);
        postRepository.save(post);
        return new RedirectView("/profile");
    }

    @PostMapping("/profile/posts/{id}/edit")
    public RedirectView editPost(@PathVariable Long id,
                                 @AuthenticationPrincipal OidcUser principal,
                                 @RequestParam String title,
                                 @RequestParam String content) {
        Post post = postRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Post not found"));

        if (post.getUser() == null || !principal.getEmail().equals(post.getUser().getEmail())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only edit your own posts");
        }

        post.setTitle(title);
        post.setContent(content);
        postRepository.save(post);
        return new RedirectView("/profile");
    }

    @PostMapping("/profile/posts/{id}/delete")
    public RedirectView deletePost(@PathVariable Long id,
                                   @AuthenticationPrincipal OidcUser principal) {
        Post post = postRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Post not found"));

        if (post.getUser() == null || !principal.getEmail().equals(post.getUser().getEmail())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only delete your own posts");
        }
        postRepository.delete(post);
        return new RedirectView("/profile");
    }

    @PostMapping("/profile/posts/{id}/comments")
    public RedirectView addComment(@PathVariable Long id,
                                   @AuthenticationPrincipal OidcUser principal,
                                   @RequestParam String content) {
        Post post = postRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Post not found"));
        User user = userRepository.findUserByEmail(principal.getEmail())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        Comment comment = new Comment(content);
        comment.setUser(user);
        comment.setPost(post);
        commentRepository.save(comment);
        return new RedirectView("/profile/" + post.getUser().getId());
    }

    @PostMapping("/profile/comments/{id}/edit")
    public RedirectView editComment(@PathVariable Long id,
                                    @AuthenticationPrincipal OidcUser principal,
                                    @RequestParam String content) {
        Comment comment = commentRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Comment not found"));

        if (comment.getUser() == null || !principal.getEmail().equals(comment.getUser().getEmail())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only edit your own comments");
        }

        comment.setContent(content);
        commentRepository.save(comment);
        return new RedirectView("/profile/" + comment.getPost().getUser().getId());
    }


    @PostMapping("/profile/comments/{id}/delete")
    public RedirectView deleteComment(@PathVariable Long id, @AuthenticationPrincipal OidcUser principal) {
        Comment comment = commentRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Comment not found"));

        if (comment.getUser() == null || !principal.getEmail().equals(comment.getUser().getEmail())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only delete your own comments");
        }

        Long profileId = comment.getPost().getUser().getId();
        commentRepository.delete(comment);
        return new RedirectView("/profile/" + profileId);
    }

    private void addFeed(Model model, User profileUser, User me) {
        List<Post> posts = new ArrayList<>(postRepository.findByUserId(profileUser.getId()));
        posts.sort(Comparator.comparing(Post::getId, Comparator.nullsLast(Comparator.reverseOrder())));

        Map<Long, List<Comment>> commentsByPost = new HashMap<>();
        posts.forEach(p -> commentsByPost.put(p.getId(), new ArrayList<>()));
        for (Comment c : commentRepository.findAllByOrderByIdAsc()) {
            if (c.getPost() != null && commentsByPost.containsKey(c.getPost().getId())) {
                commentsByPost.get(c.getPost().getId()).add(c);
            }
        }

        model.addAttribute("posts", posts);
        model.addAttribute("commentsByPost", commentsByPost);
        model.addAttribute("postLikes", postLikeRepository.findAllByOrderByIdAsc());
        model.addAttribute("commentLikes", commentLikeRepository.findAllByOrderByIdAsc());
        model.addAttribute("reactionTypes", ReactionType.values());
        model.addAttribute("currentUser", me);
        model.addAttribute("returnTo", me != null && me.getId().equals(profileUser.getId())
                ? "/profile" : "/profile/" + profileUser.getId());
    }
}
