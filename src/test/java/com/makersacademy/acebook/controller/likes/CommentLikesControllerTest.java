package com.makersacademy.acebook.controller.likes;

import com.makersacademy.acebook.model.Comment;
import com.makersacademy.acebook.model.User;
import com.makersacademy.acebook.model.like.CommentLike;
import com.makersacademy.acebook.model.like.ReactionType;
import com.makersacademy.acebook.repository.CommentRepository;
import com.makersacademy.acebook.repository.UserRepository;
import com.makersacademy.acebook.repository.like.CommentLikeRepository;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(CommentLikesController.class)
@AutoConfigureMockMvc(addFilters = false)
public class CommentLikesControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CommentLikeRepository commentLikeRepository;
    @MockitoBean
    private CommentRepository commentRepository;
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
        Comment comment = new Comment();
        comment.setId(10L);

        loginAs("test@email.com");
        when(userRepository.findUserByUsername("test@email.com")).thenReturn(Optional.of(user));
        when(commentRepository.findById(10L)).thenReturn(Optional.of(comment));
        when(commentLikeRepository.findByUserAndComment(user, comment)).thenReturn(Optional.empty());

        mockMvc.perform(post("/comments/10/like")
                        .param("reaction", "LOVE"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/posts"));

        ArgumentCaptor<CommentLike> captor = ArgumentCaptor.forClass(CommentLike.class);
        verify(commentLikeRepository).save(captor.capture());
        assertThat(captor.getValue().getUser()).isSameAs(user);
        assertThat(captor.getValue().getComment()).isSameAs(comment);
        assertThat(captor.getValue().getReaction()).isSameAs(ReactionType.LOVE);
        verify(commentLikeRepository, never()).delete(any());
    }

    @Test
    public void testReactSameReactionRemovesLike() throws Exception {
        User user = new User("test@email.com");
        user.setId(1L);
        Comment comment = new Comment();
        comment.setId(10L);
        CommentLike existingLike = new CommentLike(user, comment, ReactionType.LIKE);

        loginAs("test@email.com");
        when(userRepository.findUserByUsername("test@email.com")).thenReturn(Optional.of(user));
        when(commentRepository.findById(10L)).thenReturn(Optional.of(comment));
        when(commentLikeRepository.findByUserAndComment(user, comment)).thenReturn(Optional.of(existingLike));

        mockMvc.perform(post("/comments/10/like")
                        .param("reaction", "LIKE"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/posts"));

        verify(commentLikeRepository).delete(existingLike);
        verify(commentLikeRepository, never()).save(any());
    }

    @Test
    public void testReactDifferentReactionUpdatesExistingLike() throws Exception {
        User user = new User("test@email.com");
        user.setId(1L);
        Comment comment = new Comment();
        comment.setId(10L);
        CommentLike existingLike = new CommentLike(user, comment, ReactionType.LIKE);

        loginAs("test@email.com");
        when(userRepository.findUserByUsername("test@email.com")).thenReturn(Optional.of(user));
        when(commentRepository.findById(10L)).thenReturn(Optional.of(comment));
        when(commentLikeRepository.findByUserAndComment(user, comment)).thenReturn(Optional.of(existingLike));

        mockMvc.perform(post("/comments/10/like")
                        .param("reaction", "LOVE"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/posts"));

        verify(commentLikeRepository).save(existingLike);
        assertThat(existingLike.getReaction()).isSameAs(ReactionType.LOVE);
        verify(commentLikeRepository, never()).delete(any());
    }

    @Test
    public void testReactErrorsWhenCommentNotFound() throws Exception {
        User user = new User("test@email.com");
        user.setId(1L);

        loginAs("test@email.com");
        when(userRepository.findUserByUsername("test@email.com")).thenReturn(Optional.of(user));
        when(commentRepository.findById(99L)).thenReturn(Optional.empty());

        mockMvc.perform(post("/comments/99/like")
                        .param("reaction", "LIKE"))
                .andExpect(status().isOk())
                .andExpect(view().name("/error"))
                .andExpect(model().attribute("errorMessage", "No comment found"));

        verify(commentLikeRepository, never()).save(any());
        verify(commentLikeRepository, never()).delete(any());
    }

    @Test
    public void testReactErrorsWhenUserNotFound() throws Exception {
        loginAs("test@email.com");
        when(userRepository.findUserByUsername("test@email.com")).thenReturn(Optional.empty());

        mockMvc.perform(post("/comments/10/like")
                        .param("reaction", "LIKE"))
                .andExpect(status().isOk())
                .andExpect(view().name("/error"))
                .andExpect(model().attribute("errorMessage", "Operation failed - try again later"));

        verify(commentLikeRepository, never()).save(any());
        verify(commentLikeRepository, never()).delete(any());
    }

    @Test
    public void testReactWithInvalidReactionReturns400() throws Exception {
        loginAs("test@email.com");

        mockMvc.perform(post("/comments/10/like")
                        .param("reaction", "BANANA"))
                .andExpect(status().isBadRequest());

        verify(commentLikeRepository, never()).save(any());
        verify(commentLikeRepository, never()).delete(any());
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
