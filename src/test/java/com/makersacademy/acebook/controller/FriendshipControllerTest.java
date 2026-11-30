package com.makersacademy.acebook.controller;

import com.makersacademy.acebook.model.Friendship;
import com.makersacademy.acebook.model.User;
import com.makersacademy.acebook.repository.FriendshipRepository;
import com.makersacademy.acebook.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(FriendshipController.class)
@AutoConfigureMockMvc(addFilters = false)
public class FriendshipControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private FriendshipRepository friendshipRepository;

    @MockitoBean
    private UserRepository userRepository;
    private User me;
    private User bob;
    private User carol;

    @BeforeEach
    public void setUp() {
        me = savedUser(1L, "me@email.com");
        bob = savedUser(2L, "bob@email.com");
        carol = savedUser(3L, "carol@email.com");
        loginAs("me@email.com");
        when(userRepository.findUserByEmail("me@email.com")).thenReturn(Optional.of(me));
        when(userRepository.findById(2L)).thenReturn(Optional.of(bob));
    }

    @AfterEach
    public void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    public void testListFriendsReturnsTheOtherUserWhicheverSideSentTheRequest() throws Exception {
        when(friendshipRepository.findAcceptedFor(me)).thenReturn(List.of(
                accepted(10L, me, bob), accepted(11L, carol, me)));

        mockMvc.perform(get("/friends"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(2))
                .andExpect(jsonPath("$[1].id").value(3))
                .andExpect(jsonPath("$[0].email").doesNotExist());
    }

    @Test
    public void testListFriendsReturns404WhenNoLocalUser() throws Exception {
        loginAs("ghost@email.com");
        mockMvc.perform(get("/friends")).andExpect(status().isNotFound());
        verifyNoInteractions(friendshipRepository);
    }

    @Test
    public void testIncomingReturnsPendingRequestsSentToMe() throws Exception {
        when(friendshipRepository.findByAddresseeAndStatus(me, Friendship.Status.PENDING))
                .thenReturn(List.of(pending(10L, bob, me)));
        mockMvc.perform(get("/friends/requests/incoming"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].requestId").value(10))
                .andExpect(jsonPath("$[0].from.id").value(2))
                .andExpect(jsonPath("$[0].to.id").value(1));
    }

    @Test
    public void testOutgoingReturnsPendingRequestsSentByMe() throws Exception {
        when(friendshipRepository.findByRequesterAndStatus(me, Friendship.Status.PENDING))
                .thenReturn(List.of(pending(10L, me, bob)));
        mockMvc.perform(get("/friends/requests/outgoing"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].requestId").value(10))
                .andExpect(jsonPath("$[0].from.id").value(1))
                .andExpect(jsonPath("$[0].to.id").value(2));
    }

    @Test
    public void testSendSavesPendingRequest() throws Exception {
        when(friendshipRepository.saveAndFlush(any())).thenAnswer(invocation -> {
            Friendship f = invocation.getArgument(0);
            f.setId(10L);
            return f;
        });
        mockMvc.perform(post("/friends/requests/2"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.requestId").value(10))
                .andExpect(jsonPath("$.to.id").value(2));
        ArgumentCaptor<Friendship> captor = ArgumentCaptor.forClass(Friendship.class);
        verify(friendshipRepository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getRequester()).isEqualTo(me);
        assertThat(captor.getValue().getAddressee()).isEqualTo(bob);
        assertThat(captor.getValue().getStatus()).isEqualTo(Friendship.Status.PENDING);
    }

    @Test
    public void testSendToSelfReturns400() throws Exception {
        mockMvc.perform(post("/friends/requests/1")).andExpect(status().isBadRequest());
        verify(friendshipRepository, never()).saveAndFlush(any());
    }

    @Test
    public void testSendToMissingUserReturns404() throws Exception {
        mockMvc.perform(post("/friends/requests/99")).andExpect(status().isNotFound());
        verify(friendshipRepository, never()).saveAndFlush(any());
    }

    @Test
    public void testSendWhenRequestAlreadyPendingReturns409() throws Exception {
        when(friendshipRepository.findBetween(me, bob))
                .thenReturn(Optional.of(pending(10L, bob, me)));
        mockMvc.perform(post("/friends/requests/2")).andExpect(status().isConflict());
        verify(friendshipRepository, never()).saveAndFlush(any());
    }

    @Test
    public void testSendWhenAlreadyFriendsReturns409() throws Exception {
        when(friendshipRepository.findBetween(me, bob))
                .thenReturn(Optional.of(accepted(10L, me, bob)));
        mockMvc.perform(post("/friends/requests/2")).andExpect(status().isConflict());
        verify(friendshipRepository, never()).saveAndFlush(any());
    }

    @Test
    public void testSendReturns409WhenDatabaseRejectsDuplicate() throws Exception {
        when(friendshipRepository.saveAndFlush(any()))
                .thenThrow(new DataIntegrityViolationException("duplicate"));
        mockMvc.perform(post("/friends/requests/2")).andExpect(status().isConflict());
    }

    @Test
    public void testRecipientCanAccept() throws Exception {
        Friendship request = pending(10L, bob, me);
        when(friendshipRepository.findById(10L)).thenReturn(Optional.of(request));
        mockMvc.perform(post("/friends/requests/10/accept"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(2));
        assertThat(request.getStatus()).isEqualTo(Friendship.Status.ACCEPTED);
    }

    @Test
    public void testSenderCannotAccept() throws Exception {
        Friendship request = pending(10L, me, bob);
        when(friendshipRepository.findById(10L)).thenReturn(Optional.of(request));
        mockMvc.perform(post("/friends/requests/10/accept")).andExpect(status().isNotFound());
        assertThat(request.getStatus()).isEqualTo(Friendship.Status.PENDING);
    }

    @Test
    public void testAcceptAlreadyAcceptedReturns404() throws Exception {
        when(friendshipRepository.findById(10L)).thenReturn(Optional.of(accepted(10L, bob, me)));
        mockMvc.perform(post("/friends/requests/10/accept")).andExpect(status().isNotFound());
    }

    @Test
    public void testRecipientCanDecline() throws Exception {
        Friendship request = pending(10L, bob, me);
        when(friendshipRepository.findById(10L)).thenReturn(Optional.of(request));
        mockMvc.perform(delete("/friends/requests/10")).andExpect(status().isNoContent());
        verify(friendshipRepository).delete(request);
    }

    @Test
    public void testSenderCanCancel() throws Exception {
        Friendship request = pending(10L, me, bob);
        when(friendshipRepository.findById(10L)).thenReturn(Optional.of(request));
        mockMvc.perform(delete("/friends/requests/10")).andExpect(status().isNoContent());
        verify(friendshipRepository).delete(request);
    }

    @Test
    public void testStrangerCannotDeleteRequest() throws Exception {
        when(friendshipRepository.findById(10L)).thenReturn(Optional.of(pending(10L, bob, carol)));
        mockMvc.perform(delete("/friends/requests/10")).andExpect(status().isNotFound());
        verify(friendshipRepository, never()).delete(any());
    }

    @Test
    public void testCannotDeclineAcceptedFriendship() throws Exception {
        when(friendshipRepository.findById(10L)).thenReturn(Optional.of(accepted(10L, bob, me)));
        mockMvc.perform(delete("/friends/requests/10")).andExpect(status().isNotFound());
        verify(friendshipRepository, never()).delete(any());
    }

    @Test
    public void testUnfriendDeletesFriendship() throws Exception {
        Friendship friendship = accepted(10L, bob, me);
        when(friendshipRepository.findBetween(me, bob)).thenReturn(Optional.of(friendship));
        mockMvc.perform(delete("/friends/2")).andExpect(status().isNoContent());
        verify(friendshipRepository).delete(friendship);
    }

    @Test
    public void testUnfriendPendingRequestReturns404() throws Exception {
        when(friendshipRepository.findBetween(me, bob))
                .thenReturn(Optional.of(pending(10L, me, bob)));
        mockMvc.perform(delete("/friends/2")).andExpect(status().isNotFound());
        verify(friendshipRepository, never()).delete(any());
    }

    @Test
    public void testUnfriendNonFriendReturns404() throws Exception {
        mockMvc.perform(delete("/friends/2")).andExpect(status().isNotFound());
        verify(friendshipRepository, never()).delete(any());
    }

    // -- some helper stuff --

    private User savedUser(Long id, String email) {
        User u = new User(email);
        u.setId(id);
        return u;
    }

    private Friendship pending(Long id, User requester, User addressee) {
        Friendship f = new Friendship(requester, addressee);
        f.setId(id);
        return f;
    }

    private Friendship accepted(Long id, User requester, User addressee) {
        Friendship f = pending(id, requester, addressee);
        f.setStatus(Friendship.Status.ACCEPTED);
        return f;
    }

    private void loginAs(String email) {
        OidcIdToken idToken = OidcIdToken.withTokenValue("test-token")
                .subject("auth0|123")
                .claim("email", email)
                .build();
        List<SimpleGrantedAuthority> authorities = List.of(new SimpleGrantedAuthority("ROLE_USER"));
        DefaultOidcUser principal = new DefaultOidcUser(authorities, idToken);
        SecurityContextHolder.getContext().setAuthentication(
                new OAuth2AuthenticationToken(principal, authorities, "okta"));
    }
}