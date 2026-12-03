package com.makersacademy.acebook.controller;

import com.makersacademy.acebook.model.Comment;
import com.makersacademy.acebook.model.Friendship;
import com.makersacademy.acebook.model.Post;
import com.makersacademy.acebook.model.User;
import com.makersacademy.acebook.model.like.CommentLike;
import com.makersacademy.acebook.model.like.PostLike;
import com.makersacademy.acebook.model.like.ReactionType;
import com.makersacademy.acebook.repository.like.CommentLikeRepository;
import com.makersacademy.acebook.repository.like.PostLikeRepository;
import com.makersacademy.acebook.repository.CommentRepository;
import com.makersacademy.acebook.repository.FriendshipRepository;
import com.makersacademy.acebook.repository.PostRepository;
import com.makersacademy.acebook.repository.UserRepository;
import net.minidev.json.JSONUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.view.RedirectView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;


@Controller
public class PostsController {

    public record PostResponse(Long id, String content, Long user_id, String title) {
        static PostResponse from(Post post) {
            return new PostResponse(
                    post.getId(),
                    post.getContent(),
                    post.getUser().getId(),
                    post.getTitle()
            );
        }
    }

    @Autowired
    PostRepository postRepository;

    @Autowired
    UserRepository userRepository;

    @Autowired
    CommentRepository commentRepository;

    @Autowired
    PostLikeRepository postLikeRepository;

    @Autowired
    CommentLikeRepository commentLikeRepository;

    @Autowired
    FriendshipRepository friendshipRepository;

    private static final int MAX_SUGGESTIONS = 5;

    @GetMapping("/posts")
    public String index(Model model) {
        Iterable<Post> posts = postRepository.findAllByOrderByIdDesc();
        Iterable<PostLike> postLikes = postLikeRepository.findAllByOrderByIdAsc();
        Iterable<Comment> comments = commentRepository.findAllByOrderByIdAsc();
        Iterable<CommentLike> commentLikes = commentLikeRepository.findAllByOrderByIdAsc();

        Map<Long, List<Comment>> commentsByPost = new HashMap<>();
        posts.forEach(p -> commentsByPost.put(p.getId(), new ArrayList<>()));
        for (Comment c : comments) {
            if (c.getPost() != null && commentsByPost.containsKey(c.getPost().getId())) {
                commentsByPost.get(c.getPost().getId()).add(c);
            }
        }

        User me = currentUserOrNull();
        List<User> friends = List.of();
        List<User> suggestions = List.of();
        if (me != null) {
            friends = friendshipRepository.findAcceptedFor(me).stream()
                    .map(f -> f.getRequester().getId().equals(me.getId()) ? f.getAddressee() : f.getRequester())
                    .toList();
            List<Friendship> incoming = friendshipRepository.findByAddresseeAndStatus(me, Friendship.Status.PENDING);
            List<Friendship> outgoing = friendshipRepository.findByRequesterAndStatus(me, Friendship.Status.PENDING);

            Set<Long> excluded = new HashSet<>();
            excluded.add(me.getId());
            friends.forEach(u -> excluded.add(u.getId()));
            incoming.forEach(f -> excluded.add(f.getRequester().getId()));
            outgoing.forEach(f -> excluded.add(f.getAddressee().getId()));
            suggestions = userRepository.findAll().stream()
                    .filter(User::isEnabled)
                    .filter(u -> !excluded.contains(u.getId()))
                    .limit(MAX_SUGGESTIONS)
                    .toList();
        }

        model.addAttribute("reactionTypes", ReactionType.values());
        model.addAttribute("commentLikes", commentLikes);
        model.addAttribute("postLikes", postLikes);
        model.addAttribute("comments", comments);
        model.addAttribute("commentsByPost", commentsByPost);
        model.addAttribute("comment", new Comment());
        model.addAttribute("posts", posts);
        model.addAttribute("post", new Post());
        model.addAttribute("currentUser", me);
        model.addAttribute("friends", friends);
        model.addAttribute("friendIds", friends.stream().map(User::getId).collect(java.util.stream.Collectors.toSet()));
        model.addAttribute("suggestions", suggestions);
        return "posts/index";
    }

    private User currentUserOrNull() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof DefaultOidcUser principal)) {
            return null;
        }
        Object email = principal.getAttributes().get("email");
        return email == null ? null : userRepository.findUserByEmail(email.toString()).orElse(null);
    }

    @GetMapping("/users/{userId}/posts") // find post by user id
    @ResponseBody
    public List<PostResponse> findByUserId(@PathVariable Long userId) {
        return postRepository.findByUserId(userId)
                .stream()
                .map(PostResponse::from)
                .toList();
    }

    @PostMapping("/posts")
    public RedirectView create(@ModelAttribute Post post) {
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
            post.setUser(loggedInUser);

            postRepository.save(post);
            return new RedirectView("/posts");
    }

    @GetMapping("/edit/{post_id}")
    public String showEdit(Model model, @PathVariable Long post_id,
                           @RequestParam(required = false) String returnTo) {
        Post post = postRepository.findPostById(post_id);

        model.addAttribute("post", post);
        model.addAttribute("returnTo", safeReturnTo(returnTo));
        return "posts/edit";
    }

    @PostMapping("/edit/{post_id}")
    public RedirectView update(@ModelAttribute Post post, @PathVariable Long post_id,
                               @RequestParam(required = false) String returnTo) {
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
        post.setUser(loggedInUser);
        post.setId(post_id);

        if (loggedInUser.getId().equals(post.getUser().getId())) {
            postRepository.save(post);
        } else {
            throw new IllegalStateException("You can only edit your own posts");
        }

        return new RedirectView(safeReturnTo(returnTo));
    }
  
    @PostMapping("/posts/{id}/delete")
    public RedirectView delete(@PathVariable Long id,
                               @RequestParam(required = false) String returnTo) {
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

        User owner = targetPost.getUser();

        if (owner == null) {
            throw new IllegalStateException("You can only delete your own posts");
        } else if (owner.getId().equals(loggedInUser.getId())) {
            postRepository.delete(targetPost);
            return new RedirectView(safeReturnTo(returnTo));
        } else {
            throw new IllegalStateException("You can only delete your own posts");
        }
    }
 
  

    static String safeReturnTo(String returnTo) {
        if (returnTo == null || !returnTo.startsWith("/") || returnTo.startsWith("//") || returnTo.contains("\\")) {
            return "/posts";
        }
        return returnTo;
    }
}
