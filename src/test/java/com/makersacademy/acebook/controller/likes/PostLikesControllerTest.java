package com.makersacademy.acebook.controller.likes;

import com.makersacademy.acebook.model.Post;
import com.makersacademy.acebook.model.User;
import com.makersacademy.acebook.model.like.PostLike;
import com.makersacademy.acebook.model.like.ReactionType;
import com.makersacademy.acebook.repository.PostRepository;
import com.makersacademy.acebook.repository.UserRepository;
import com.makersacademy.acebook.repository.like.PostLikeRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PostLikesController.class)
@AutoConfigureMockMvc(addFilters = false)
public class PostLikesControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PostLikeRepository postLikeRepository;
    @MockitoBean
    private PostRepository postRepository;
    @MockitoBean
    private UserRepository userRepository;

    @AfterEach
    public void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    public void testReactCreatesLikeWhenNoneExists() throws Exception {
        User user = new User("test@email.com");
        user.setId(1L);
        Post post = new Post();
        post.setId(10L);

        loginAs("test@email.com");
        when(userRepository.findUserByUsername("test@email.com")).thenReturn(Optional.of(user));
        when(postRepository.findById(10L)).thenReturn(Optional.of(post));
        when(postLikeRepository.findByUserAndPost(user, post)).thenReturn(Optional.empty());

        mockMvc.perform(post("/posts/10/like")
                        .param("reaction", "LOVE"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/posts"));

        ArgumentCaptor<PostLike> captor = ArgumentCaptor.forClass(PostLike.class);
        verify(postLikeRepository).save(captor.capture());
        assertThat(captor.getValue().getUser()).isSameAs(user);
        assertThat(captor.getValue().getPost()).isSameAs(post);
        assertThat(captor.getValue().getReaction()).isSameAs(ReactionType.LOVE);
        verify(postLikeRepository, never()).delete(any());
    }

    @Test
    public void testReactSameReactionRemovesLike() throws Exception {
        User user = new User("test@email.com");
        user.setId(1L);
        Post post = new Post();
        post.setId(10L);
        ReactionType reaction = ReactionType.LIKE;
        PostLike existingLike = new PostLike(user, post, reaction);

        loginAs("test@email.com");
        when(userRepository.findUserByUsername("test@email.com")).thenReturn(Optional.of(user));
        when(postRepository.findById(10L)).thenReturn(Optional.of(post));
        when(postLikeRepository.findByUserAndPost(user, post)).thenReturn(Optional.of(existingLike));

        mockMvc.perform(post("/posts/10/like")
                        .param("reaction", "LIKE"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/posts"));

        verify(postLikeRepository).delete(existingLike);
        verify(postLikeRepository, never()).save(any());
    }

    @Test
    public void testToggleLikeErrorsWhenPostNotFound() throws Exception {
        User user = new User("test@email.com");
        user.setId(1L);

        loginAs("test@email.com");
        when(userRepository.findUserByUsername("test@email.com")).thenReturn(Optional.of(user));
        when(postRepository.findById(99L)).thenReturn(Optional.empty());

        mockMvc.perform(post("/posts/99/like")
                        .param("reaction", "LIKE"))
                .andExpect(status().isOk())
                .andExpect(view().name("/error"))
                .andExpect(model().attribute("errorMessage", "No post found"));

        verify(postLikeRepository, never()).save(any());
        verify(postLikeRepository, never()).delete(any());
    }

    @Test
    public void testToggleLikeErrorsWhenUserNotFound() throws Exception {
        loginAs("test@email.com");
        when(userRepository.findUserByUsername("test@email.com")).thenReturn(Optional.empty());

        mockMvc.perform(post("/posts/10/like")
                        .param("reaction", "LIKE"))
                .andExpect(status().isOk())
                .andExpect(view().name("/error"))
                .andExpect(model().attribute("errorMessage", "Operation failed - try again later"));

        verify(postLikeRepository, never()).save(any());
        verify(postLikeRepository, never()).delete(any());
    }

    @Test
    public void testReactDifferentReactionUpdatesExistingLike() throws Exception {
        User user = new User("test@email.com");
        user.setId(1L);
        Post post = new Post();
        post.setId(10L);
        PostLike existingLike = new PostLike(user, post, ReactionType.LIKE);

        loginAs("test@email.com");
        when(userRepository.findUserByUsername("test@email.com")).thenReturn(Optional.of(user));
        when(postRepository.findById(10L)).thenReturn(Optional.of(post));
        when(postLikeRepository.findByUserAndPost(user, post)).thenReturn(Optional.of(existingLike));

        mockMvc.perform(post("/posts/10/like")
                        .param("reaction", "LOVE"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/posts"));

        verify(postLikeRepository).save(existingLike);
        assertThat(existingLike.getReaction()).isSameAs(ReactionType.LOVE);
        verify(postLikeRepository, never()).delete(any());

    }

    @Test
    public void testReactWithInvalidReactionReturns400() throws Exception {
        loginAs("test@email.com");

        mockMvc.perform(post("/posts/10/like")
                        .param("reaction", "BANANA"))
                .andExpect(status().isBadRequest());

        verify(postLikeRepository, never()).save(any());
        verify(postLikeRepository, never()).delete(any());
    }

    public void loginAs(String email) {
        OidcIdToken idToken = OidcIdToken.withTokenValue("test-token")
                .subject("test-subject")
                .claim("email", email)
                .build();
        List<SimpleGrantedAuthority> authorities = List.of(new SimpleGrantedAuthority("ROLE_USER"));
        DefaultOidcUser principal = new DefaultOidcUser(authorities, idToken);
        SecurityContextHolder.getContext().setAuthentication(
                new OAuth2AuthenticationToken(principal, authorities, "okta"));
    }
}