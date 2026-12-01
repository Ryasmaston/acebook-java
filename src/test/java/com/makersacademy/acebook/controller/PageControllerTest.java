package com.makersacademy.acebook.controller;

import com.makersacademy.acebook.model.Comment;
import org.mockito.ArgumentCaptor;
import com.makersacademy.acebook.repository.CommentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.makersacademy.acebook.model.Post;
import com.makersacademy.acebook.model.User;
import com.makersacademy.acebook.repository.PostRepository;
import com.makersacademy.acebook.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;
import java.util.Optional;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.junit.jupiter.api.Assertions.assertEquals;


@WebMvcTest(PageController.class)
@AutoConfigureMockMvc(addFilters = false)
public class PageControllerTest {

    private static final String AUTH0_ID = "auth0|123";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private PostRepository postRepository;

    @MockitoBean
    private CommentRepository commentRepository;

    @AfterEach
    public void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    public void redirectRootToPosts() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/posts"));
    }

    @Test
    public void testMyProfileShowsLoggedInUserAndPosts() throws Exception {
        User me = savedUser(1L, "me@email.com");
        loginAs("me@email.com");
        when(userRepository.findUserByEmail("me@email.com")).thenReturn(Optional.of(me));
        List<Post> myPosts = List.of(new Post("My content", "My title", me));
        when(postRepository.findByUserId(1L)).thenReturn(myPosts);

        mockMvc.perform(get("/profile"))
                .andExpect(status().isOk())
                .andExpect(view().name("profile"))
                .andExpect(model().attribute("user", me))
                .andExpect(model().attribute("posts", myPosts))
                .andExpect(model().attribute("isOwnProfile", true))
                .andExpect(content().string(containsString("Portrait_Placeholder.png")))
                .andExpect(content().string(not(containsString("profile-bio"))))
                .andExpect(content().string(containsString("account-settings-button")));
    }

    @Test
    public void testMyProfileReturns404WhenNoLocalUser() throws Exception {
        loginAs("ghost@email.com");
        when(userRepository.findUserByEmail("ghost@email.com")).thenReturn(Optional.empty());

        mockMvc.perform(get("/profile")).andExpect(status().isNotFound());
    }

    @Test
    public void testViewSomeoneElsesProfileHidesPrivateInfo() throws Exception {
        User other = savedUser(2L, "other@email.com");
        loginAs("me@email.com");
        when(userRepository.findById(2L)).thenReturn(Optional.of(other));

        mockMvc.perform(get("/profile/2"))
                .andExpect(status().isOk())
                .andExpect(view().name("profile"))
                .andExpect(model().attribute("user", other))
                .andExpect(model().attribute("isOwnProfile", false));
    }

    @Test
    public void testViewMyOwnProfileByIdShowsPrivateInfo() throws Exception {
        User me = savedUser(1L, "me@email.com");
        loginAs("me@email.com");
        when(userRepository.findById(1L)).thenReturn(Optional.of(me));

        mockMvc.perform(get("/profile/1"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("isOwnProfile", true))
                .andExpect(content().string(containsString("account-settings-button")));
    }

    @Test
    public void testViewProfileReturns404WhenIdMissing() throws Exception {
        loginAs("me@email.com");
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        mockMvc.perform(get("/profile/99")).andExpect(status().isNotFound());
    }

    @Test
    public void testViewSomeoneElsesProfileShowsPictureAndBio() throws Exception {
        User other = savedUser(2L, "other@email.com");
        other.setProfilePictureUrl("https://example.com/pic.jpg");
        other.setBio("Test bio");
        loginAs("me@email.com");
        when(userRepository.findById(2L)).thenReturn(Optional.of(other));

        mockMvc.perform(get("/profile/2"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("https://example.com/pic.jpg")))
                .andExpect(content().string(containsString("Test bio")))
                .andExpect(content().string(not(containsString("account-settings-button"))));
    }

    @Test
    public void testAccountSettingsShowsLoggedInUser() throws Exception {
        User me = savedUser(1L, "me@email.com");
        loginAs("me@email.com");
        when(userRepository.findUserByEmail("me@email.com")).thenReturn(Optional.of(me));

        mockMvc.perform(get("/account-settings"))
                .andExpect(status().isOk())
                .andExpect(view().name("account-settings"))
                .andExpect(model().attribute("user", me));
    }

    @Test
    public void testAccountSettingsReturns404WhenNoLocalUser() throws Exception {
        loginAs("ghost@email.com");
        when(userRepository.findUserByEmail("ghost@email.com")).thenReturn(Optional.empty());

        mockMvc.perform(get("/account-settings"))
                .andExpect(status().isNotFound());
    }

    @Test
    public void testEditProfileSavesBioAndPicture() throws Exception {
        User me = savedUser(1L, "me@email.com");
        loginAs("me@email.com");
        when(userRepository.findUserByEmail("me@email.com")).thenReturn(Optional.of(me));

        mockMvc.perform(post("/profile/edit")
                        .param("bio", "New bio")
                        .param("profilePictureUrl", "https://example.com/new.jpg"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/profile"));

        verify(userRepository).save(me);
        assertEquals("New bio", me.getBio());
        assertEquals("https://example.com/new.jpg", me.getProfilePictureUrl());
    }

    @Test
    public void testAddPostSavesItForLoggedInUser() throws Exception {
        User me = savedUser(1L, "me@email.com");
        loginAs("me@email.com");
        when(userRepository.findUserByEmail("me@email.com")).thenReturn(Optional.of(me));

        mockMvc.perform(post("/profile/posts")
                        .param("content", "My new post"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/profile"));

        ArgumentCaptor<Post> captor = ArgumentCaptor.forClass(Post.class);
        verify(postRepository).save(captor.capture());
        assertEquals("My new post", captor.getValue().getContent());
        assertEquals(me, captor.getValue().getUser());
    }


    @Test
    public void testEditOwnPostSavesTitleAndContent() throws Exception {
        User me = savedUser(1L, "me@email.com");
        Post post = createPost(10L, me);
        loginAs("me@email.com");
        when(postRepository.findById(10L)).thenReturn(Optional.of(post));

        mockMvc.perform(post("/profile/posts/10/edit")
                        .param("title", "New title")
                        .param("content", "New content"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/profile"));

        verify(postRepository).save(post);
        assertEquals("New title", post.getTitle());
        assertEquals("New content", post.getContent());
    }

    @Test
    public void testEditPostReturns404WhenPostMissing() throws Exception {
        loginAs("me@email.com");
        when(postRepository.findById(99L)).thenReturn(Optional.empty());

        mockMvc.perform(post("/profile/posts/99/edit")
                        .param("title", "Title")
                        .param("content", "Content"))
                .andExpect(status().isNotFound());
    }

    @Test
    public void testDeleteOwnPostDeletesIt() throws Exception {
        User me = savedUser(1L, "me@email.com");
        Post post = createPost(10L, me);
        loginAs("me@email.com");
        when(postRepository.findById(10L)).thenReturn(Optional.of(post));

        mockMvc.perform(post("/profile/posts/10/delete"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/profile"));

        verify(postRepository).delete(post);

    }

    @Test
    public void testDeletePostReturns404WhenPostMissing() throws Exception {
        loginAs("me@email.com");
        when(postRepository.findById(99L)).thenReturn(Optional.empty());

        mockMvc.perform(post("/profile/posts/99/delete"))
                .andExpect(status().isNotFound());
    }


    @Test
    public void testAddCommentOnOwnPostSavesItAndRedirectsToMyProfile() throws Exception {
        User me = savedUser(1L, "me@email.com");
        Post myPost = createPost(10L, me);
        loginAs("me@email.com");
        when(postRepository.findById(10L)).thenReturn(Optional.of(myPost));
        when(userRepository.findUserByEmail("me@email.com")).thenReturn(Optional.of(me));

        mockMvc.perform(post("/profile/posts/10/comments")
                        .param("content", "Nice post"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/profile/1"));

        ArgumentCaptor<Comment> captor = ArgumentCaptor.forClass(Comment.class);
        verify(commentRepository).save(captor.capture());
        assertEquals("Nice post", captor.getValue().getContent());
        assertEquals(me, captor.getValue().getUser());
        assertEquals(myPost, captor.getValue().getPost());
    }

    @Test
    public void testEditCommentReturns404WhenCommentMissing() throws Exception {
        loginAs("me@email.com");
        when(commentRepository.findById(99L)).thenReturn(Optional.empty());

        mockMvc.perform(post("/profile/comments/99/edit")
                        .param("content", "Content"))
                .andExpect(status().isNotFound());
    }

    @Test
    public void testAddCommentOnSomeoneElsesPostRedirectsToTheirProfile() throws Exception {
        User me = savedUser(1L, "me@email.com");
        User other = savedUser(2L, "other@email.com");
        Post theirPost = createPost(20L, other);
        loginAs("me@email.com");
        when(postRepository.findById(20L)).thenReturn(Optional.of(theirPost));
        when(userRepository.findUserByEmail("me@email.com")).thenReturn(Optional.of(me));

        mockMvc.perform(post("/profile/posts/20/comments")
                        .param("content", "Hello!"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/profile/2"));

        ArgumentCaptor<Comment> captor = ArgumentCaptor.forClass(Comment.class);
        verify(commentRepository).save(captor.capture());
        assertEquals(me, captor.getValue().getUser());
        assertEquals(theirPost, captor.getValue().getPost());
    }

    @Test
    public void testEditOwnCommentOnSomeoneElsesPostSavesContent() throws Exception {
        User me = savedUser(1L, "me@email.com");
        User other = savedUser(2L, "other@email.com");
        Post theirPost = createPost(20L, other);
        Comment myComment = createComment(5L, "Old comment", me, theirPost);
        loginAs("me@email.com");
        when(commentRepository.findById(5L)).thenReturn(Optional.of(myComment));

        mockMvc.perform(post("/profile/comments/5/edit")
                        .param("content", "Updated comment"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/profile/2"));

        verify(commentRepository).save(myComment);
        assertEquals("Updated comment", myComment.getContent());
    }

    @Test
    public void testDeleteOwnCommentOnOwnPostDeletesIt() throws Exception {
        User me = savedUser(1L, "me@email.com");
        Post myPost = createPost(10L, me);
        Comment myComment = createComment(5L, "My comment", me, myPost);
        loginAs("me@email.com");
        when(commentRepository.findById(5L)).thenReturn(Optional.of(myComment));

        mockMvc.perform(post("/profile/comments/5/delete"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/profile/1"));

        verify(commentRepository).delete(myComment);
    }

    @Test
    public void testDeleteCommentReturns404WhenCommentMissing() throws Exception {
        loginAs("me@email.com");
        when(commentRepository.findById(99L)).thenReturn(Optional.empty());

        mockMvc.perform(post("/profile/comments/99/delete"))
                .andExpect(status().isNotFound());
    }

    @Test
    public void testDeleteSomeoneElsesPostIsForbidden() throws Exception {
        User other = savedUser(2L, "other@email.com");
        Post theirPost = createPost(20L, other);
        loginAs("me@email.com");
        when(postRepository.findById(20L)).thenReturn(Optional.of(theirPost));

        mockMvc.perform(post("/profile/posts/20/delete"))
                .andExpect(status().isForbidden());

        verify(postRepository, never()).delete(any());
    }

    @Test
    public void testEditSomeoneElsesCommentIsForbidden() throws Exception {
        User other = savedUser(2L, "other@email.com");
        Post theirPost = createPost(20L, other);
        Comment theirComment = createComment(5L, "Their comment", other, theirPost);
        loginAs("me@email.com");
        when(commentRepository.findById(5L)).thenReturn(Optional.of(theirComment));

        mockMvc.perform(post("/profile/comments/5/edit")
                        .param("content", "Hacked"))
                .andExpect(status().isForbidden());

        verify(commentRepository, never()).save(any());
    }


    private User savedUser(Long id, String email) {
        User u = new User(email);
        u.setId(id);
        return u;
    }

    private void loginAs(String email) {
        loginAs(email, AUTH0_ID);
    }

    private void loginAs(String email, String subject) {
        OidcIdToken idToken = OidcIdToken.withTokenValue("test-token")
                .subject(subject)
                .claim("email", email)
                .build();
        List<SimpleGrantedAuthority> authorities = List.of(new SimpleGrantedAuthority("ROLE_USER"));
        DefaultOidcUser principal = new DefaultOidcUser(authorities, idToken);
        SecurityContextHolder.getContext().setAuthentication(
                new OAuth2AuthenticationToken(principal, authorities, "okta"));
    }

    private Post createPost(Long id, User user) {
        Post post = new Post();
        post.setId(id);
        post.setUser(user);
        return post;
    }

    private Comment createComment(Long id, String content, User user, Post post) {
        Comment comment = new Comment(content);
        comment.setId(id);
        comment.setUser(user);
        comment.setPost(post);
        return comment;
    }

}
